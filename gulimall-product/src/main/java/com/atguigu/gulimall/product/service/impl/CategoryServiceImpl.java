package com.atguigu.gulimall.product.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;


@Slf4j
@Service("categoryService")
public class CategoryServiceImpl extends ServiceImpl<CategoryDao, CategoryEntity> implements CategoryService {

    @Autowired
    private CategoryBrandRelationService categoryBrandRelationService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RedissonClient redisson;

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

    /**
     * 修改分类后触发缓存失效模式：清空 category 分区的所有缓存
     * （一级分类、catalogJson 等），下次查询时主动回源并回填最新数据。
     */
    @CacheEvict(value = "category", allEntries = true)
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
     * 查询所有一级分类。
     * 使用 Spring Cache：结果放入 category 缓存分区，缓存命中时方法不再执行。
     */
    @Cacheable(cacheNames = {"category"}, key = "'level1Categorys'")
    @Override
    public List<CategoryEntity> getLevel1Categorys() {
        log.info("getLevel1Categorys 查询数据库...");
        return baseMapper.selectList(new QueryWrapper<CategoryEntity>().eq("parent_cid", 0));
    }

    /**
     * 查询首页二、三级分类数据，按一级分类 id 分组。
     * 改用 Spring Cache：结果放入 category 分区，key 为方法名，与一级分类缓存一并被失效清除。
     */
    @Cacheable(value = "category", key = "#root.method.name")
    @Override
    public Map<String, List<Catelog2Vo>> getCatalogJson() {
        log.info("getCatalogJson 查询数据库...");
        return getCatalogJsonFromDb();
    }

    /**
     * 用 Redisson 可重入锁替代手写 setnx 锁：
     * - 锁名按锁的粒度命名（这里只锁 catalogJson 这一份分类数据，不与其他业务共用同一把锁）；
     * - lock() 阻塞式抢锁，无需自旋，也无需手动续期（看门狗）和 lua 删锁；
     * - 读数据加读锁、写数据加写锁，可解决缓存一致性中的读写乱序问题。
     */
    private Map<String, List<Catelog2Vo>> getCatalogJsonFromDbWithRedissonLock() {
        RLock lock = redisson.getLock("catalogJson-lock");
        lock.lock();
        try {
            // 双重检查：等待锁期间可能已有请求回填了缓存，避免重复查库
            String catalogJson = stringRedisTemplate.opsForValue().get("catalogJson");
            if (!StringUtils.isEmpty(catalogJson)) {
                return JSON.parseObject(catalogJson, new TypeReference<Map<String, List<Catelog2Vo>>>() {});
            }
            Map<String, List<Catelog2Vo>> catalogJsonFromDb = getCatalogJsonFromDb();
            stringRedisTemplate.opsForValue().set("catalogJson", JSON.toJSONString(catalogJsonFromDb));
            return catalogJsonFromDb;
        } finally {
            lock.unlock();
        }
    }

    /**
     * 分布式锁：基于 Redis setnx 抢锁，只有抢到锁的请求才查库并回填缓存，
     * 没抢到的自旋等待重试，避免集群部署下本地锁 synchronized 失效导致的缓存击穿。
     */
    private Map<String, List<Catelog2Vo>> getCatalogJsonFromDbWithRedisLock() {
        String uuid = UUID.randomUUID().toString();
        ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
        // 1. 占坑：setnx，只有一个请求能设置成功
        Boolean locked = ops.setIfAbsent("lock", uuid, 300, TimeUnit.SECONDS);
        if (Boolean.TRUE.equals(locked)) {
            log.info("获取分布式锁成功...");
            // 2. 设置过期时间，必须和加锁是同步的，原子的
            // 双重检查：等待锁期间可能已有请求回填了缓存，避免重复查库
            String catalogJson = ops.get("catalogJson");
            if (!StringUtils.isEmpty(catalogJson)) {
                return JSON.parseObject(catalogJson, new TypeReference<Map<String, List<Catelog2Vo>>>() {});
            }
            try {
                // 查数据库并写入缓存，均在锁内完成
                Map<String, List<Catelog2Vo>> catalogJsonFromDb = getCatalogJsonFromDb();
                ops.set("catalogJson", JSON.toJSONString(catalogJsonFromDb));
                return catalogJsonFromDb;
            } finally {
                String lua = "if redis.call('get',KEYS[1]) == ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end";
                // 3. 释放锁也必须是同步的，原子的
                stringRedisTemplate.execute(new DefaultRedisScript<>(lua, Long.class), Collections.singletonList("lock"), uuid);
            }
        }
        log.info("获取分布式锁失败...等待重试");
        // 2. 没抢到锁：休眠 100ms 后自旋重试
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("分布式锁等待被中断", e);
        }
        return getCatalogJsonFromDbWithRedisLock();
    }

    /**
     * 本地锁版本：单机部署时用 synchronized 保证只有一个线程查库并回填缓存。
     * 集群部署下每个实例各持一把锁、互不干扰，仍会击穿数据库，故默认使用 Redis 分布式锁版本。
     */
    private Map<String, List<Catelog2Vo>> getCatalogJsonFromDbWithLocalLock() {
        synchronized (this) {
            // 双重检查：等待锁期间可能已有线程回填了缓存，避免重复查库
            String catalogJson = stringRedisTemplate.opsForValue().get("catalogJson");
            if (!StringUtils.isEmpty(catalogJson)) {
                return JSON.parseObject(catalogJson, new TypeReference<Map<String, List<Catelog2Vo>>>() {});
            }
            Map<String, List<Catelog2Vo>> catalogJsonFromDb = getCatalogJsonFromDb();
            stringRedisTemplate.opsForValue().set("catalogJson", JSON.toJSONString(catalogJsonFromDb));
            return catalogJsonFromDb;
        }
    }

    /** 真正查询数据库并组装三级分类数据 */
    private Map<String, List<Catelog2Vo>> getCatalogJsonFromDb() {
        log.info("查数据库");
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