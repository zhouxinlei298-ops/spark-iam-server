"""已撤回 MAC 提议的历史向量；不属于当前 opaque 凭证契约。"""
import base64
import hashlib
import hmac
import json
from pathlib import Path

def b64(value):
    return base64.urlsafe_b64encode(value).rstrip(b'=').decode('ascii')

def lp(value):
    raw = value if isinstance(value, bytes) else value.encode('utf-8')
    return len(raw).to_bytes(4, 'big') + raw

def encode(key, kid, fields):
    payload = b''.join(lp(value) for value in fields)
    message = b''.join(lp(value) for value in ('SPARKIAM_PUBLIC_ACCOUNT_ACTION', 'v1', kid, payload))
    mac = hmac.new(key, message, hashlib.sha256).digest()
    return payload.hex(), message.hex(), f'v1.{kid}.{b64(payload)}.{b64(mac)}'

def valid_mac(key, ticket):
    try:
        version, kid, payload_text, mac_text = ticket.split('.')
        if version != 'v1':
            return False
        payload = base64.urlsafe_b64decode(payload_text + '=' * (-len(payload_text) % 4))
        mac = base64.urlsafe_b64decode(mac_text + '=' * (-len(mac_text) % 4))
        if b64(payload) != payload_text or b64(mac) != mac_text or len(mac) != 32:
            return False
        message = b''.join(lp(value) for value in ('SPARKIAM_PUBLIC_ACCOUNT_ACTION', version, kid, payload))
        return hmac.compare_digest(mac, hmac.new(key, message, hashlib.sha256).digest())
    except (ValueError, TypeError):
        return False


def verify():
    fixture = json.loads(Path(__file__).with_name('public-account-action-v1.json').read_text())
    for vector in fixture['vectors']:
        payload, message, token = encode(bytes.fromhex(fixture['publicTestKeyHex']), fixture['kid'], vector['fields'])
        assert payload == vector['payloadHex']
        assert message == vector['macInputHex']
        assert hmac.compare_digest(token, vector['ticket'])
        assert valid_mac(bytes.fromhex(fixture['publicTestKeyHex']), token)
        assert not valid_mac(bytes.fromhex(fixture['publicTestKeyHex']), vector['tamperedTicket'])
    print(f"公开 MAC 编码向量通过：{len(fixture['vectors'])}；不代表运行态安全验收")

if __name__ == '__main__':
    import sys
    if '--historical-only' not in sys.argv:
        raise SystemExit('此 MAC 方案已撤回，不参与当前验收；历史检查需显式 --historical-only')
    verify()
