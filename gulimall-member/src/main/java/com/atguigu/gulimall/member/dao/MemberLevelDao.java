package com.atguigu.gulimall.member.dao;

import com.atguigu.gulimall.member.entity.MemberLevelEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会员等级
 * 
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 20:37:52
 */
@Mapper
public interface MemberLevelDao extends BaseMapper<MemberLevelEntity> {

	/**
	 * 获取默认会员等级
	 */
	MemberLevelEntity getDefaultLevel();
}
