package com.atguigu.gulimall.product.service.impl;

import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;
import com.atguigu.gulimall.product.dao.CategoryDao;
import com.atguigu.gulimall.product.entity.CategoryEntity;
import com.atguigu.gulimall.product.service.CategoryBrandRelationService;
import com.atguigu.gulimall.product.service.CategoryService;
import com.atguigu.gulimall.product.vo.Catelog2Vo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@Service("categoryService")
public class CategoryServiceImpl extends ServiceImpl<CategoryDao, CategoryEntity> implements CategoryService {

    @Autowired
    private CategoryBrandRelationService categoryBrandRelationService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<CategoryEntity> page = this.page(
                new Query<CategoryEntity>().getPage(params),
                new QueryWrapper<CategoryEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public List<CategoryEntity> listWithTree() {
        List<CategoryEntity> categoryEntities = baseMapper.selectList(null);

        List<CategoryEntity> level1Menus = categoryEntities.stream()
                .map(categoryEntity -> {
                    categoryEntity.setChildren(getChildrens(categoryEntity, categoryEntities));
                    return categoryEntity;
                }).sorted(Comparator.comparingInt(CategoryEntity::getSort))
                .filter(categoryEntity -> categoryEntity.getParentCid() == 0)
                .collect(Collectors.toList());

        return level1Menus;
    }

    /**
     * 查找分类的完整路径（父-子-孙）
     */
    @Override
    public Long[] findCatelogPath(Long catelogId) {
        List<Long> paths = new ArrayList<>();
        List<Long> parentPath = findParentPath(catelogId, paths);
        // 递归收集到的是 孙-子-父，反转成 父-子-孙
        Collections.reverse(parentPath);
        return parentPath.toArray(new Long[parentPath.size()]);
    }

    private List<Long> findParentPath(Long catelogId, List<Long> paths) {
        paths.add(catelogId);
        CategoryEntity category = this.getById(catelogId);
        if (category.getParentCid() != 0) {
            findParentPath(category.getParentCid(), paths);
        }
        return paths;
    }

    @Transactional
    @Override
    public void updateCascade(CategoryEntity category) {
        this.updateById(category);
        categoryBrandRelationService.updateCategory(category.getCatId(), category.getName());
    }

    @Override
    public Integer removeMenusByIds(List<Long> list) {
        return 0;
    }

    /**
     * 查询所有一级分类
     */
    @Override
    public List<CategoryEntity> getLevel1Categorys() {
        return baseMapper.selectList(new QueryWrapper<CategoryEntity>().eq("parent_cid", 0));
    }

    /**
     * 查询首页二、三级分类数据，按一级分类 id 分组
     */
    @Override
    public Map<String, List<Catelog2Vo>> getCatalogJson() {
        System.out.println("查数据库");
        // 一次性查出所有分类并按父 id 分组，后面逐级组装时无需重复查库
        Map<Long, List<CategoryEntity>> childrenByParentId = baseMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(CategoryEntity::getParentCid));

        // 按一级分类 id 分组，每级只需要调用一个语义明确的组装方法
        return getLevel1Categorys().stream().collect(Collectors.toMap(
                level1 -> level1.getCatId().toString(),
                level1 -> buildLevel2Vos(level1, childrenByParentId)
        ));
    }

    /** 组装某个一级分类下的所有二级分类 */
    private List<Catelog2Vo> buildLevel2Vos(CategoryEntity level1,
                                            Map<Long, List<CategoryEntity>> childrenByParentId) {
        return childrenOf(level1, childrenByParentId).stream()
                .map(level2 -> buildLevel2Vo(level1, level2, childrenByParentId))
                .collect(Collectors.toList());
    }

    /** 组装单个二级分类，并带上它的三级分类 */
    private Catelog2Vo buildLevel2Vo(CategoryEntity level1, CategoryEntity level2,
                                     Map<Long, List<CategoryEntity>> childrenByParentId) {
        Catelog2Vo vo = new Catelog2Vo(level1.getCatId().toString(), null,
                level2.getCatId().toString(), level2.getName());
        vo.setCatalog3List(childrenOf(level2, childrenByParentId).stream()
                .map(level3 -> buildLevel3Vo(level2, level3))
                .collect(Collectors.toList()));
        return vo;
    }

    /** 组装单个三级分类 */
    private Catelog2Vo.Catelog3Vo buildLevel3Vo(CategoryEntity level2, CategoryEntity level3) {
        return new Catelog2Vo.Catelog3Vo(level2.getCatId().toString(),
                level3.getCatId().toString(), level3.getName());
    }

    /** 取子分类，没有子分类时返回空列表，避免 null 判断 */
    private List<CategoryEntity> childrenOf(CategoryEntity parent,
                                            Map<Long, List<CategoryEntity>> childrenByParentId) {
        return childrenByParentId.getOrDefault(parent.getCatId(), Collections.emptyList());
    }

    //递归查找所有菜单的子菜单
    private List<CategoryEntity> getChildrens(CategoryEntity root, List<CategoryEntity> all) {
        List<CategoryEntity> children = all.stream()
                .filter(categoryEntity -> categoryEntity.getParentCid() == root.getCatId())
                .map(categoryEntity -> {
                    categoryEntity.setChildren(getChildrens(categoryEntity, all));
                    return categoryEntity;
                }).sorted(Comparator.comparingInt(CategoryEntity::getSort))
                .collect(Collectors.toList());
        return children;

    }
}