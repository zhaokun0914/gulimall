package com.atguigu.gulimall.product.dao;

import com.atguigu.gulimall.product.entity.AttrEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品属性
 * 
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 15:20:59
 */
@Mapper
public interface AttrDao extends BaseMapper<AttrEntity> {

    /**
     * 从给定的属性 id 中筛选出需要检索（search_type = 1）的属性 id
     */
    List<Long> selectSearchAttrIds(@Param("attrIds") List<Long> attrIds);
}
