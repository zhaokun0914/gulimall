package com.atguigu.gulimall.product.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.atguigu.gulimall.product.entity.CategoryEntity;
import com.atguigu.gulimall.product.service.CategoryService;
import com.atguigu.gulimall.product.vo.Catelog2Vo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 商城首页页面跳转
 */
@Controller
public class IndexController {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 首页：查询一级分类供左侧导航栏渲染
     */
    @GetMapping({"/", "/index.html"})
    public String indexPage(Model model) {
        List<CategoryEntity> categorys = categoryService.getLevel1Categorys();
        model.addAttribute("categorys", categorys);
        return "index";
    }

    /**
     * 首页二、三级分类数据，供 catalogLoader.js 渲染导航面板
     */
    @ResponseBody
    @GetMapping("/index/json/catalog.json")
    public Map<String, List<Catelog2Vo>> getCatalogJson() {
        ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
        // 缓存中存放的是 json 字符串
        String catalogJson = ops.get("catalogJson");
        if (StringUtils.isEmpty(catalogJson)) {
            synchronized (this) {
                System.out.println("缓存不命中...查询数据库...");
                // 缓存中存放的是 json 字符串
                catalogJson = ops.get("catalogJson");
                if (StringUtils.isEmpty(catalogJson)) {
                    // 缓存未命中：查数据库，并把对象序列化为 json 放入缓存
                    Map<String, List<Catelog2Vo>> catalogJsonFromDb = categoryService.getCatalogJson();
                    ops.set("catalogJson", JSON.toJSONString(catalogJsonFromDb));
                    return catalogJsonFromDb;
                }
            }
        }
        System.out.println("缓存命中...直接返回...");
        // 缓存命中：将 json 反序列化为对象返回
        return JSON.parseObject(catalogJson, new TypeReference<Map<String, List<Catelog2Vo>>>() {});
    }

    @ResponseBody
    @GetMapping({"/hello"})
    public String hello() {
        ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
        // 保存数据
        ops.set("hello", "world_" + UUID.randomUUID().toString());
        // 查询数据
        System.out.println("之前保存的数据：" + ops.get("hello"));
        return "hello";
    }
}
