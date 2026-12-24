/**
 * Copyright (c) 2016-2019 人人开源 All rights reserved.
 *
 * https://www.renren.io
 *
 * 版权所有，侵权必究！
 */

package com.atguigu.common.utils;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import org.apache.http.HttpStatus;

import java.util.HashMap;
import java.util.Map;

/**
 * 返回数据
 *
 * @author Mark sunlightcs@gmail.com
 */
public class R extends HashMap<String, Object> {
	private static final long serialVersionUID = 1L;
	
	public R() {
		put("code", 0);
		put("msg", "success");
	}
	
	public static R error() {
		return error(HttpStatus.SC_INTERNAL_SERVER_ERROR, "未知异常，请联系管理员");
	}
	
	public static R error(String msg) {
		return error(HttpStatus.SC_INTERNAL_SERVER_ERROR, msg);
	}
	
	public static R error(int code, String msg) {
		R r = new R();
		r.put("code", code);
		r.put("msg", msg);
		return r;
	}

	public static R ok(String msg) {
		R r = new R();
		r.put("msg", msg);
		return r;
	}
	
	public static R ok(Map<String, Object> map) {
		R r = new R();
		r.putAll(map);
		return r;
	}
	
	public static R ok() {
		return new R();
	}

	public R put(String key, Object value) {
		super.put(key, value);
		return this;
	}

	/**
	 * 获取响应状态码，供远程调用方判断结果
	 */
	public Integer getCode() {
		return (Integer) this.get("code");
	}

	/**
	 * 设置响应数据
	 */
	public R setData(Object data) {
		put("data", data);
		return this;
	}

	/**
	 * 将响应中的 data（默认反序列化为 Map）按指定泛型类型解析。
	 * 远程调用的返回值经过 Feign 解码后丢失了泛型信息，需借助 fastjson 的 TypeReference 还原。
	 */
	public <T> T getData(TypeReference<T> typeReference) {
		return getData("data", typeReference);
	}

	/**
	 * 从响应中按指定 key 取出数据并按指定泛型类型解析，兼容远程接口返回的非 data 字段
	 */
	public <T> T getData(String key, TypeReference<T> typeReference) {
		Object data = get(key);
		String jsonString = JSON.toJSONString(data);
		return JSON.parseObject(jsonString, typeReference);
	}
}
