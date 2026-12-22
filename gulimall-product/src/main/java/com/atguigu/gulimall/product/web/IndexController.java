package com.atguigu.gulimall.product.web;

import com.atguigu.gulimall.product.entity.CategoryEntity;
import com.atguigu.gulimall.product.service.CategoryService;
import com.atguigu.gulimall.product.vo.Catelog2Vo;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RCountDownLatch;
import org.redisson.api.RLock;
import org.redisson.api.RReadWriteLock;
import org.redisson.api.RSemaphore;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 商城首页页面跳转
 */
@Slf4j
@Controller
public class IndexController {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RedissonClient redissonClient;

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
        // 缓存读取、分布式锁与查库逻辑统一收敛到 service
        return categoryService.getCatalogJson();
    }

    @ResponseBody
    @GetMapping({"/hello"})
    public String hello() {
        ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
        // 保存数据
        ops.set("hello", "world_" + UUID.randomUUID().toString());
        // 查询数据
        log.info("之前保存的数据：{}", ops.get("hello"));
        return "hello";
    }

    /**
     * 写数据加写锁：写锁是排它锁（互斥锁），写锁未释放期间读锁、写锁都必须等待，
     * 保证并发读到的始终是最新数据。
     */
    @ResponseBody
    @GetMapping("/write")
    public String writeValue() {
        String s = "";
        RReadWriteLock readWriteLock = redissonClient.getReadWriteLock("rw-lock");
        // 1. 改数据加写锁
        RLock wLock = readWriteLock.writeLock();
        try {
            wLock.lock();
            log.info("写锁加锁成功...{}", Thread.currentThread().getId());
            s = UUID.randomUUID().toString();
            ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
            ops.set("writeValue", s);
            TimeUnit.SECONDS.sleep(30);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("写锁等待被中断", e);
        } finally {
            log.info("写锁释放...{}", Thread.currentThread().getId());
            wLock.unlock();
        }
        return s;
    }

    /**
     * 读数据加读锁：读锁是共享锁，读+读并发不互斥；
     * 写锁存在时读锁阻塞，直到写锁释放。
     */
    @ResponseBody
    @GetMapping("/read")
    public String readValue() {
        String s = "";
        RReadWriteLock readWriteLock = redissonClient.getReadWriteLock("rw-lock");
        // 2. 读数据加读锁
        RLock rLock = readWriteLock.readLock();
        try {
            rLock.lock();
            log.info("读锁加锁成功...{}", Thread.currentThread().getId());
            ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
            s = ops.get("writeValue");
            TimeUnit.SECONDS.sleep(30);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("读锁等待被中断", e);
        } finally {
            log.info("读锁释放...{}", Thread.currentThread().getId());
            rLock.unlock();
        }
        return s;
    }

    /**
     * 车库停车（信号量）：假设 3 个车位，占一个车位减一，开走释放一个加一。
     * 信号量也可用作分布式限流。
     */
    @ResponseBody
    @GetMapping("/park")
    public String park() throws InterruptedException {
        RSemaphore park = redissonClient.getSemaphore("park");
        // 初始化 3 个车位（trySetPermits 幂等，已存在则不覆盖）
        park.trySetPermits(3);
        // 获取一个信号（占一个车位），阻塞式：无空位则一直等待
        park.acquire();
        return "ok";
    }

    /**
     * 车开走：释放一个车位。
     */
    @ResponseBody
    @GetMapping("/go")
    public String go() {
        RSemaphore park = redissonClient.getSemaphore("park");
        // 释放一个信号（释放一个车位）
        park.release();
        return "ok";
    }

    /**
     * 分布式闭锁：模拟放假锁门，5 个班全部走完（计数归零）才能锁大门。
     */
    @ResponseBody
    @GetMapping("/lockDoor")
    public String lockDoor() throws InterruptedException {
        RCountDownLatch door = redissonClient.getCountDownLatch("door");
        door.trySetCount(5);
        // 等待闭锁完成（计数减到 0）
        door.await();
        return "放假了...";
    }

    /**
     * 每个班走一个人，计数减 1。
     */
    @ResponseBody
    @GetMapping("/gogogo/{id}")
    public String gogogo(@PathVariable("id") Long id) {
        RCountDownLatch door = redissonClient.getCountDownLatch("door");
        // 计数 -1
        door.countDown();
        return id + "班的人都走了...";
    }
}
