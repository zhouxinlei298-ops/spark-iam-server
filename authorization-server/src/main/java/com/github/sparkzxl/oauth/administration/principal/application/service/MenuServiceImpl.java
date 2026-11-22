package com.github.sparkzxl.oauth.administration.principal.application.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.tree.TreeUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.dto.DeleteDTO;
import com.google.common.collect.Lists;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.http.entity.ContentType;
import com.github.sparkzxl.oauth.administration.principal.application.convert.MenuConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuNode;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.ExtendedAttributeService;
import com.github.sparkzxl.oauth.administration.principal.application.service.MenuService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AutoSegmentSequenceRepository;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * <p>
 * 菜单 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MenuServiceImpl implements MenuService {

    private final MenuRepository menuRepository;
    private final ResourceRepository resourceRepository;
    private final AutoSegmentSequenceRepository autoSegmentSequenceRepository;
    private final ExtendedAttributeService extendedAttributeService;

    /**
     * 分页条件查询
     *
     * @param menuDto 菜单DTO对象
     * @param page 分页入参
     * @return Page<MenuVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public Page<MenuVO> page(Page<Menu> page, MenuDTO menuDto) {
        queryPageCheck(menuDto);
        Menu menu = convertPageQueryMenu(menuDto);
        QueryWrapper<Menu> queryWrapper = new QueryWrapper<>(menu);
        buildPageQueryWrapper(menu, queryWrapper);
        if (ObjectUtils.isNotEmpty(menuDto.getCreatedAtStart())) {
            queryWrapper.lambda()
                    .ge(Menu::getCreatedAt, menuDto.getCreatedAtStart().atStartOfDay());
        }
        if (ObjectUtils.isNotEmpty(menuDto.getCreatedAtEnd())) {
            queryWrapper.lambda()
                    .le(Menu::getCreatedAt, menuDto.getCreatedAtEnd().atTime(23, 59, 59));
        }
        if (CollectionUtils.isNotEmpty(menuDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.MENU.getCode(), menuDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Menu::getId, ownerIdList);
            } else {
                return new Page<>(page.getCurrent(), page.getSize());
            }
        }
        Page<Menu> menuPage = menuRepository.page(page, queryWrapper);
        return enhancePageResult(convertMenuVoPage(menuPage));
    }

    /**
     * 分页条件检查
     *
     * @param menuDto 菜单DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryPageCheck(MenuDTO menuDto) {

    }

    /**
     * 分页查询模型转换
     *
     * @param menuDto 菜单DTO对象
     * @return Menu
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Menu convertPageQueryMenu(MenuDTO menuDto) {
        return MenuConvert.INSTANCE.convertMenu(menuDto);
    }

    /**
     * 构建分页查询条件
     *
     * @param menu 菜单
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildPageQueryWrapper(Menu menu, QueryWrapper<Menu> queryWrapper) {

    }

    /**
     * 分页,增强返回参数追加
     *
     * @param menuVoPage 分页显示VO
     * @return Page<Menu>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<MenuVO> enhancePageResult(Page<MenuVO> menuVoPage) {
        menuVoPage.getRecords().forEach(menuVo -> {
        });
        return menuVoPage;
    }

    /**
     * 分页显示模型转换
     *
     * @param page 分页显示VO
     * @return Page<Menu>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Page<MenuVO> convertMenuVoPage(Page<Menu> page) {
        return MenuConvert.INSTANCE.convertMenuVoPage(page);
    }

    /**
     * 集合条件查询
     *
     * @param menuDto 菜单DTO对象
     * @return List<MenuVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public List<MenuVO> list(MenuDTO menuDto) {
        queryListCheck(menuDto);
        Menu menu = convertMenuListQuery(menuDto);
        QueryWrapper<Menu> queryWrapper = new QueryWrapper<>(menu);
        buildListQueryWrapper(menu, queryWrapper);
        if (CollectionUtils.isNotEmpty(menuDto.getConditionList())) {
            List<Long> ownerIdList = extendedAttributeService.findOwnerIds(AttributeSubjectType.MENU.getCode(), menuDto.getConditionList());
            if (CollectionUtils.isNotEmpty(ownerIdList)) {
                queryWrapper.lambda().in(Menu::getId, ownerIdList);
            } else {
                return Collections.emptyList();
            }
        }
        List<Menu> menuList = menuRepository.list(queryWrapper.last(QueryLimiter.listLimitSql()));
        List<MenuVO> menuVoList = convertMenuVoList(menuList);
        return enhanceListResult(menuVoList);
    }

    /**
     * 集合条件检查
     *
     * @param menuDto 菜单DTO对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void queryListCheck(MenuDTO menuDto) {

    }

    /**
     * 列表查询模型转换
     *
     * @param menuDto 菜单DTO对象
     * @return Page<Menu>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Menu convertMenuListQuery(MenuDTO menuDto) {
        return MenuConvert.INSTANCE.convertMenu(menuDto);
    }

    /**
     * 构建列表查询条件
     *
     * @param menu 菜单
     * @param queryWrapper 查询Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildListQueryWrapper(Menu menu, QueryWrapper<Menu> queryWrapper) {

    }

    /**
     * 列表显示模型转换
     *
     * @param menuList 菜单列表
     * @return List<MenuVO>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public List<MenuVO> convertMenuVoList(List<Menu> menuList) {
        return MenuConvert.INSTANCE.convertMenuVoList(menuList);
    }

    /**
     * 集合,增强返回参数追加
     *
     * @param menuVoList 菜单VO列表
     * @return List<Menu>
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private List<MenuVO> enhanceListResult(List<MenuVO> menuVoList) {
        menuVoList.forEach(menuVo -> {
        });
        return menuVoList;
    }

    /**
     * 单条条件查询
     *
     * @param id id
     * @return MenuVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    public MenuVO getById(Long id) {
        Menu menu = menuRepository.getByIdCache(id);
        MenuVO menuVo = convertMenuVo(menu);
        return enhanceResult(menuVo);
    }

    /**
     * 详情显示模型转换
     *
     * @param menu 菜单
     * @return MenuVO
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private MenuVO convertMenuVo(Menu menu) {
        return MenuConvert.INSTANCE.convertMenuVo(menu);
    }

    /**
     * 单条，增强返回参数追加
     *
     * @param menuVo 菜单VO
     * @return Menu
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private MenuVO enhanceResult(MenuVO menuVo) {
        return menuVo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTree> routers(String appId, List<Long> roleIdList) {
        if (CollectionUtils.isEmpty(roleIdList)) {
            return Collections.emptyList();
        }
        return menuRepository.treeListByRoleIdList(appId, roleIdList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTree> findMenuTreeList(MenuDTO menuDto) {
        Menu menu = MenuConvert.INSTANCE.convertMenu(menuDto);
        List<MenuInfoTree> treeList = TreeUtils.buildTree(menuRepository.findMenuTreeList(menu));
        attachMenuAttributeValues(treeList);
        return treeList;
    }

    /**
     * 为菜单树批量聚合扩展属性取值；单次属性查询，避免逐节点往返。
     *
     * @param treeList 菜单树列表参数
     * @author zhouxinlei
     * @since 2026-11-22
     */
    private void attachMenuAttributeValues(List<MenuInfoTree> treeList) {
        List<Long> menuIdList = new ArrayList<>();
        collectMenuIds(treeList, menuIdList);
        if (menuIdList.isEmpty()) {
            return;
        }
        Map<Long, Map<String, Object>> attributeValues =
                extendedAttributeService.loadAttributeValues(AttributeSubjectType.MENU.getCode(), menuIdList);
        fillMenuAttributeValues(treeList, attributeValues);
    }

    private void collectMenuIds(List<MenuInfoTree> nodes, List<Long> menuIdList) {
        if (CollectionUtils.isEmpty(nodes)) {
            return;
        }
        for (MenuInfoTree node : nodes) {
            menuIdList.add(node.getId());
            collectMenuIds(node.getChildren(), menuIdList);
        }
    }

    private void fillMenuAttributeValues(List<MenuInfoTree> nodes, Map<Long, Map<String, Object>> attributeValues) {
        if (CollectionUtils.isEmpty(nodes)) {
            return;
        }
        for (MenuInfoTree node : nodes) {
            node.setCustomData(new LinkedHashMap<>(attributeValues.getOrDefault(node.getId(), Collections.emptyMap())));
            fillMenuAttributeValues(node.getChildren(), attributeValues);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTree> allMenuTreeList(MenuDTO menuDto) {
        List<MenuInfoTree> treeList = Lists.newArrayList();
        MenuInfoTree menuInfoTree = new MenuInfoTree();
        menuInfoTree.setId(0L);
        menuInfoTree.setLabel("全部");
        menuInfoTree.setParentId(-1L);
        menuInfoTree.setSort(0);
        treeList.add(menuInfoTree);
        Menu menu = MenuConvert.INSTANCE.convertMenu(menuDto);
        List<MenuInfoTree> menuTreeList = menuRepository.findMenuTreeList(menu);
        treeList.addAll(menuTreeList);
        return TreeUtils.buildTree(treeList);
    }

    /**
     * 新增菜单
     *
     * @param menuSaveDto 菜单新增对象
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean save(MenuSaveDTO menuSaveDto) {
        saveCheck(menuSaveDto);
        Menu menu = convertMenuSaveModel(menuSaveDto);
        if (menu.getSort() == null) {
            // sort 列 NOT NULL 且无默认值，未传时补 0，避免插入直接落到数据库异常
            menu.setSort(0);
        }
        boolean saved = menuRepository.save(menu);
        if (saved) {
            extendedAttributeService.saveExtendedAttribute(AttributeSubjectType.MENU.getCode(), menu.getId(), menuSaveDto);
        }
        return saved;
    }

    /**
     * 保存检查
     *
     * @param menuSaveDto 菜单保存Dto
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void saveCheck(MenuSaveDTO menuSaveDto) {
        long count = menuRepository.count(new LambdaQueryWrapper<Menu>().eq(Menu::getCode, menuSaveDto.getCode()));
        ArgumentAssert.isTrue(count == 0, "菜单编码已存在");
        menuSaveDto.setId(null);
    }

    /**
     * 新增模型转换
     *
     * @param menuSaveDto 菜单保存Dto
     * @return Menu
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private Menu convertMenuSaveModel(MenuSaveDTO menuSaveDto) {
        return MenuConvert.INSTANCE.convertMenu(menuSaveDto);
    }

    /**
     * 修改菜单
     *
     * @param menuUpdateDto 菜单修改Dto
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean updateById(MenuUpdateDTO menuUpdateDto) {
        updateCheck(menuUpdateDto);
        Menu menu = convertUpdateMenuModel(menuUpdateDto);
        LambdaUpdateWrapper<Menu> lambdaUpdateWrapper = new LambdaUpdateWrapper<>(menu);
        buildUpdateWrapper(menu, lambdaUpdateWrapper);
        boolean updated = menuRepository.updateById(menu);
        if (updated) {
            extendedAttributeService.updateExtendedAttribute(AttributeSubjectType.MENU.getCode(), menu.getId(), menuUpdateDto);
        }
        return updated;
    }

    /**
     * 更新检查
     *
     * @param menuUpdateDto 菜单更新对象
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void updateCheck(MenuUpdateDTO menuUpdateDto) {
        ArgumentAssert.notNull(menuUpdateDto.getId(), "菜单ID不能为空");
        long count = menuRepository.count(new LambdaQueryWrapper<Menu>()
                .ne(Menu::getId, menuUpdateDto.getId())
                .eq(Menu::getCode, menuUpdateDto.getCode()));
        ArgumentAssert.isTrue(count == 0, "菜单编码已存在");
    }

    /**
     * 构建修改条件
     *
     * @param menu 菜单
     * @param updateWrapper 更新Wrapper
     * @author zhouxinlei
     * @since 2022-12-06
     */
    private void buildUpdateWrapper(Menu menu, LambdaUpdateWrapper<Menu> updateWrapper) {
        // 更新条件以及设值
        updateWrapper.eq(Menu::getId, menu.getId());
    }

    /**
     * 修改模型转换
     *
     * @param menuUpdateDto 菜单更新对象
     * @return Menu
     * @author zhouxinlei
     * @since 2022-12-06
     */
    public Menu convertUpdateMenuModel(MenuUpdateDTO menuUpdateDto) {
        ArgumentAssert.notNull(menuUpdateDto.getId(), "ID不能为空");
        return MenuConvert.INSTANCE.convertMenu(menuUpdateDto);
    }

    /**
     * 删除
     *
     * @param id id
     * @return boolean
     * @author zhouxinlei
     * @since 2022-12-06
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        boolean removed = menuRepository.deleteById(id);
        if (removed) {
            extendedAttributeService.deleteByOwnerId(AttributeSubjectType.MENU.getCode(), id);
        }
        return removed;
    }

    /**
     * 批量删除
     *
     * @param deleteDto 删除入参
     * @return boolean
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean deleteBatchByIds(DeleteDTO<Long> deleteDto) {
        ArgumentAssert.notNull(deleteDto.getIds(), "id集合不能为空");
        boolean removed = menuRepository.deleteBatchByIds(deleteDto.getIds());
        if (removed) {
            extendedAttributeService.deleteByOwnerIds(AttributeSubjectType.MENU.getCode(), deleteDto.getIds());
        }
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean importMenuFile(MultipartFile file) throws IOException {
        String originalFilename = file.getOriginalFilename();
        String extension = FileUtil.extName(originalFilename);
        ArgumentAssert.isTrue("json".equals(extension), "导入文件不是json文件,校验失败");
        String menuJson = IoUtil.read(file.getInputStream(), StandardCharsets.UTF_8);
        List<MenuInfoTree> menuInfoTreeList = JsonUtils.getJson().toJavaList(menuJson, MenuInfoTree.class);
        List<Menu> menuList = Lists.newArrayList();
        List<Resource> resourceList = Lists.newArrayList();
        saveMenu(menuInfoTreeList, menuList, resourceList, 0L);
        if (CollectionUtils.isNotEmpty(menuList)) {
            menuRepository.saveOrUpdateBatch(menuList);
        }
        if (CollectionUtils.isNotEmpty(resourceList)) {
            resourceRepository.saveOrUpdateBatch(resourceList);
        }
        return true;
    }

    /**
     * 保存菜单。
     *
     * @param menuInfoTreeList 菜单信息树列表
     * @param menuList         菜单列表
     * @param resourceList     资源列表
     * @param parentId         父级ID
     */
    public void saveMenu(List<MenuInfoTree> menuInfoTreeList, List<Menu> menuList, List<Resource> resourceList, Long parentId) {
        AtomicInteger atomicInteger = new AtomicInteger(1);
        for (MenuInfoTree menuInfoTree : menuInfoTreeList) {
            Menu menu = MenuConvert.INSTANCE.convertMenu(menuInfoTree);
            Menu original = menuRepository.getByCode(menuInfoTree.getCode());
            long menuId;
            if (ObjectUtils.isNotEmpty(original)) {
                menuId = original.getId();
            } else {
                menuId = IdUtil.getSnowflakeNextId();
            }
            menu.setId(menuId);
            if (ObjectUtils.isEmpty(menu.getSort())) {
                menu.setSort(atomicInteger.getAndIncrement());
            }
            menu.setParentId(parentId);
            menuList.add(menu);
            log.info("menuId:{}, parentId:{}", menuId, parentId);
            if (CollectionUtils.isNotEmpty(menuInfoTree.getChildren())) {
                saveMenu(menuInfoTree.getChildren(), menuList, resourceList, menuId);
            }
            saveResource(menuInfoTree.getButtonList(), resourceList, menuId);
            saveResource(menuInfoTree.getApiList(), resourceList, menuId);
        }
    }

    private void saveResource(List<Resource> nodeList, List<Resource> finalResourceList, Long menuId) {
        if (CollectionUtils.isNotEmpty(nodeList)) {
            List<String> codeList = nodeList.stream().map(Resource::getCode).distinct().collect(Collectors.toList());
            List<Resource> historyResourceList = resourceRepository.list(new LambdaQueryWrapper<Resource>().in(Resource::getCode, codeList));
            Map<String, Resource> resourceMap = historyResourceList.stream().collect(Collectors.toMap(Resource::getCode, Function.identity(), (k1, k2) -> k2));
            for (Resource resource : nodeList) {
                Resource historyResource = resourceMap.get(resource.getCode());
                if (ObjectUtils.isNotEmpty(historyResource)) {
                    resource.setId(historyResource.getId());
                }
                resource.setMenuId(menuId);
                resource.setTenantId(null);
                resource.setCreatedAt(null);
                resource.setUpdatedAt(null);
                resource.setCreatedBy(null);
                resource.setUpdatedBy(null);
                finalResourceList.add(resource);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @SneakyThrows(IOException.class)
    public void exportData(MenuDTO menuDto, HttpServletResponse response) {
        Menu menu = MenuConvert.INSTANCE.convertMenu(menuDto);
        List<MenuInfoTree> menuTreeList = menuRepository.findMenuTreeList(menu);
        List<MenuInfoTree> menuInfoTrees = TreeUtils.buildTree(menuTreeList);
        List<MenuNode> menuNodeList = MenuConvert.INSTANCE.convertMenuNodeList(menuInfoTrees);
        String json = JsonUtils.getJson().toJsonPretty(menuNodeList);
        InputStream inputStream = IoUtil.toUtf8Stream(json);
        ServletOutputStream outputStream = null;
        try {
            // 清空response
            response.reset();
            response.setContentType(ContentType.APPLICATION_OCTET_STREAM.getMimeType());
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String filename = "menu_config_export_".concat(System.currentTimeMillis() + ".json");
            response.setHeader("Content-disposition", "attachment;filename=" + URLEncoder.encode(filename, StandardCharsets.UTF_8.name()));
            outputStream = response.getOutputStream();
            int length;
            byte[] bs = new byte[1024];
            while ((length = inputStream.read(bs)) != -1) {
                outputStream.write(bs, 0, length);
            }
        } catch (IOException e) {
            log.error("导出菜单配置文件失败：{}", e.getMessage());
        } finally {
            if (Objects.nonNull(outputStream)) {
                outputStream.close();
            }
            if (Objects.nonNull(inputStream)) {
                inputStream.close();
            }
        }
    }
}
