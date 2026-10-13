#!/usr/bin/env python3
"""Prepare and deliver external Apollo keys without printing key material."""
import argparse
import base64
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import stat
import subprocess
import sys
import tempfile

KEYS = ('verification', 'bff-context', 'audit-ref', 'social-subject',
        'social-secret', 'smtp-password', 'oss-sealing')


def fail(message):
    raise ValueError(message)


def safe_path(path):
    path = Path(os.path.abspath(path))
    for item in (path, *path.parents):
        if item.is_symlink():
            fail('Symbolic links are not allowed in material paths')
    return path


def files(args):
    root = safe_path(args.root)
    result = {name + '-v1.key': root / 'keyring' / (name + '-v1.key') for name in KEYS}
    kek = safe_path(args.kek_file) if args.kek_file else root / 'protection/unwrapping-key-v1.bin'
    result['unwrapping-key-v1.bin'] = kek
    return result


def validate(args):
    result = files(args)
    for name, path in result.items():
        safe_path(path)
        info = path.stat()
        if not stat.S_ISREG(info.st_mode) or stat.S_IMODE(info.st_mode) not in (0o400, 0o600):
            fail('Materials must be regular files with mode 0400 or 0600')
        if info.st_uid != os.getuid():
            fail('Run as the owner of the source material files')
        if info.st_size > 128:
            fail('Material exceeds the expected size limit')
        raw = path.read_bytes()
        if name.endswith('.bin'):
            if len(raw) != 16:
                fail('Unwrapping KEK must be exactly 16 raw bytes')
        else:
            value = raw[:-2] if raw.endswith(b'\r\n') else raw[:-1] if raw.endswith(b'\n') else raw
            decoded = base64.b64decode(value, validate=True)
            if len(decoded) != 32 or base64.b64encode(decoded) != value:
                fail('Keyring material must be canonical Base64 of 32 bytes')
    values = [p.read_bytes().rstrip(b'\r\n') for n, p in result.items() if n.endswith('.key')]
    if len(set(values)) != len(KEYS):
        fail('Keyring purposes must not reuse material')
    return result


def write_file(path, value):
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, 'wb') as stream:
        stream.write(value)


def initialize(args):
    root = safe_path(args.root)
    if root.exists():
        fail('Initialization requires a new directory; existing materials are never overwritten')
    if not root.parent.is_dir():
        fail('Create the controlled parent directory first')
    staging = Path(tempfile.mkdtemp(prefix='.apollo-materials-', dir=root.parent))
    try:
        (staging / 'keyring').mkdir(mode=0o700)
        (staging / 'protection').mkdir(mode=0o700)
        for name in KEYS:
            write_file(staging / 'keyring' / (name + '-v1.key'), base64.b64encode(secrets.token_bytes(32)) + b'\n')
        write_file(staging / 'protection/unwrapping-key-v1.bin', secrets.token_bytes(16))
        # Reserve the destination without replacing a concurrently created directory.
        root.mkdir(mode=0o700)
        for name in ('keyring', 'protection'):
            (staging / name).rename(root / name)
        print('Initialized 7 independent keyring materials and one 16-byte KEK; mode 0600')
    finally:
        shutil.rmtree(staging)


def run_checked(command, data=None):
    # Tool failures may contain sensitive payloads. Never forward their output.
    result = subprocess.run(command, input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if result.returncode:
        fail('External command failed; inspect the target with a separate metadata-only command')
    return result.stdout


def kubernetes(args, material):
    for name in ('context', 'namespace', 'name'):
        if not getattr(args, name):
            fail('Kubernetes requires --context, --namespace and --name')
    if not re.fullmatch(r'[a-z0-9][a-z0-9.-]{0,251}', args.name):
        fail('Invalid Kubernetes Secret name')
    command = ['kubectl', '--context', args.context, '-n', args.namespace,
               'create', 'secret', 'generic', args.name]
    command += ['--from-file=' + name + '=' + str(path) for name, path in material.items()]
    if not args.execute:
        print('PLAN: create immutable Secret ' + args.name + ' in context ' + args.context + ', namespace ' + args.namespace)
        print('No cluster changes. Add --execute after checking the target.')
        return
    document = json.loads(run_checked(command + ['--dry-run=client', '-o', 'json']))
    document['immutable'] = True
    run_checked(['kubectl', '--context', args.context, '-n', args.namespace, 'create', '-f', '-'],
                json.dumps(document).encode())
    print('Created immutable Kubernetes Secret; no material printed')


def docker(args, material):
    if not args.context or not args.name:
        fail('Docker Swarm requires --context and --name (versioned name prefix)')
    if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9_.-]*', args.name):
        fail('Invalid Docker Secret prefix')
    base = ['docker', '--context', args.context]
    if not args.execute:
        print('PLAN: create 8 Swarm Secrets with prefix ' + args.name + ' in context ' + args.context)
        print('No remote changes. Add --execute after checking the target.')
        return
    info = json.loads(run_checked(base + ['info', '--format', '{{json .Swarm}}']))
    if not info.get('ControlAvailable'):
        fail('The Docker context must point to a Swarm manager')
    names = {name: args.name + '-' + name.rsplit('.', 1)[0] for name in material}
    existing = run_checked(base + ['secret', 'ls', '--format', '{{.Name}}']).decode().splitlines()
    if any(name in existing for name in names.values()):
        fail('A target Secret already exists; choose a new versioned prefix or reuse existing Secrets')
    for name, path in material.items():
        run_checked(base + ['secret', 'create', names[name], str(path)])
        print('Created Secret ' + names[name])
    print('If creation is interrupted, retain created Secrets; inspect metadata before continuing.')


def bare(args, material):
    if not args.destination:
        fail('Bare host preparation requires --destination')
    if not Path(args.destination).is_absolute():
        fail('--destination must be absolute')
    target = safe_path(args.destination)
    if target.exists():
        fail('Destination already exists; never overwrite deployed materials')
    if not args.execute:
        print('PLAN: copy validated materials to ' + str(target) + ' as the current user')
        print('No files written. Run as the application user with --execute.')
        return
    target.mkdir(mode=0o700)
    for folder in ('keyring', 'protection'):
        (target / folder).mkdir(mode=0o700)
    for name, path in material.items():
        write_file(target / ('protection' if name.endswith('.bin') else 'keyring') / name, path.read_bytes())
    print('Prepared owner-only files. Set APOLLO_SECURITY_KEY_DIR=' + str(target))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=('init', 'validate', 'k8s', 'docker', 'bare'))
    parser.add_argument('--root', required=True, help='Absolute controlled source directory')
    parser.add_argument('--kek-file', help='Existing .bin KEK to reuse instead of the default filename')
    parser.add_argument('--context')
    parser.add_argument('--namespace')
    parser.add_argument('--name', help='Versioned Kubernetes name or Docker name prefix')
    parser.add_argument('--destination')
    parser.add_argument('--execute', action='store_true', help='Perform explicit remote creation or host copy')
    args = parser.parse_args()
    if not Path(args.root).is_absolute():
        fail('--root must be absolute')
    os.umask(0o077)
    if args.action == 'init':
        if args.kek_file:
            fail('init generates new materials; use validate/delivery to reuse existing KEK')
        initialize(args)
        validate(args)
    else:
        material = validate(args)
        if args.action == 'validate':
            print('Validated 7 Base64/32-byte purpose keys and one raw 16-byte KEK')
        elif args.action == 'k8s':
            kubernetes(args, material)
        elif args.action == 'docker':
            docker(args, material)
        else:
            bare(args, material)


if __name__ == '__main__':
    try:
        main()
    except (ValueError, OSError, subprocess.SubprocessError):
        # Report operational context without risking key values in exception text.
        print('Failed: check source formats, owner-only permissions, new destination, and target parameters; no key values printed.', file=sys.stderr)
        sys.exit(1)
