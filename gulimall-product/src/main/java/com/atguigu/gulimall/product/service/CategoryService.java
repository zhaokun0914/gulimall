package com.atguigu.gulimall.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.gulimall.product.entity.CategoryEntity;
import com.atguigu.gulimall.product.vo.Catelog2Vo;

import java.util.List;
import java.util.Map;

/**
 * 商品三级分类
 *
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 15:20:59
 */
public interface CategoryService extends IService<CategoryEntity> {

    PageUtils queryPage(Map<String, Object> params);

    List<CategoryEntity> listWithTree();

    /**
     * 查找分类的完整路径（父-子-孙）
     */
    Long[] findCatelogPath(Long catelogId);

    /**
     * 更新分类，并同步更新其他表中的冗余分类名
     */
    void updateCascade(CategoryEntity category);

    Integer removeMenusByIds(List<Long> list);

    /**
     * 查询所有一级分类
     */
    List<CategoryEntity> getLevel1Categorys();

    /**
     * 查询首页二、三级分类数据，按一级分类 id 分组
     */
    Map<String, List<Catelog2Vo>> getCatalogJson();
}

