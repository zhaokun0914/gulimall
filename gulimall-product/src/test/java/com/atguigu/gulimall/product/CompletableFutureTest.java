package com.atguigu.gulimall.product;

import lombok.extern.slf4j.Slf4j;
import org.junit.AfterClass;
import org.junit.Test;

import java.util.concurrent.*;

/**
 * P195、商城业务-异步-CompletableFuture
 * P196、商城业务-异步-CompletableFuture-启动异步任务
 * P197、商城业务-异步-CompletableFuture-完成回调与异常感知
 * P198、商城业务-异步-CompletableFuture-handle最终处理
 * P199、商城业务-异步-CompletableFuture-线程串行化
 * P200、商城业务-异步-CompletableFuture-两任务组合-都要完成
 * P201、商城业务-异步-CompletableFuture-两任务组合-一个完成
 * P202、商城业务-异步-CompletableFuture-多任务组合
 */
@Slf4j
public class CompletableFutureTest {

    /**
     * 自定义线程池，后续异步任务都提交到这里执行
     */
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(10);

    @AfterClass
    public static void shutdown() {
        EXECUTOR.shutdown();
    }

    /**
     * P195/P196 启动异步任务：runAsync 无返回值，supplyAsync 有返回值
     */
    @Test
    public void testStartAsyncTask() throws ExecutionException, InterruptedException {
        // runAsync：无返回值
        CompletableFuture<Void> voidFuture = CompletableFuture.runAsync(() -> {
            log.info("runAsync 当前线程：{}", Thread.currentThread().getId());
        }, EXECUTOR);
        voidFuture.get();

        // supplyAsync：有返回值
        CompletableFuture<Integer> future = CompletableFuture.supplyAsync(() -> {
            log.info("supplyAsync 当前线程：{}", Thread.currentThread().getId());
            int i = 10 / 2;
            log.info("运行结果：{}", i);
            return i;
        }, EXECUTOR);

        log.info("main 当前线程：{}", Thread.currentThread().getId());
        Integer integer = future.get();
        log.info("获取异步任务结果：{}", integer);
    }

    /**
     * P197 完成回调与异常感知：whenComplete 感知结果和异常，exceptionally 处理异常并返回默认值
     */
    @Test
    public void testWhenCompleteAndExceptionally() throws ExecutionException, InterruptedException {
        CompletableFuture<Integer> future = CompletableFuture.supplyAsync(() -> {
            log.info("当前线程：{}", Thread.currentThread().getId());
            int i = 10 / 0;
            log.info("运行结果：{}", i);
            return i;
        }, EXECUTOR).whenComplete((res, exception) -> {
            // 能获取到异常信息，但不能修改返回数据
            log.info("异步任务执行完成，结果：{}，异常：{}", res, exception);
        }).exceptionally(throwable -> {
            // 感知异常并返回默认值
            log.info("异常处理：{}", throwable.getMessage());
            return 10;
        });

        log.info("main 获取结果：{}", future.get());
    }

    /**
     * P198 handle 最终处理：能感知异常并且可以自定义返回值
     */
    @Test
    public void testHandle() throws ExecutionException, InterruptedException {
        CompletableFuture<Integer> future = CompletableFuture.supplyAsync(() -> {
            log.info("当前线程：{}", Thread.currentThread().getId());
            int i = 10 / 4;
            log.info("运行结果：{}", i);
            return i;
        }, EXECUTOR).handle((res, throwable) -> {
            log.info("handle 结果：{}，异常：{}", res, throwable);
            if (res != null) {
                return res * 2;
            }
            return 0;
        });

        log.info("main 获取结果：{}", future.get());
    }

    /**
     * P199 线程串行化：thenRun / thenAccept / thenApply
     * 带 Async 的方法可以传入自定义线程池
     */
    @Test
    public void testThen() throws ExecutionException, InterruptedException {
        // thenRunAsync：不能感知上一步结果，无返回值
        CompletableFuture<Void> runFuture = CompletableFuture.supplyAsync(() -> {
            log.info("任务 1 执行，线程：{}", Thread.currentThread().getId());
            return 10;
        }, EXECUTOR).thenRunAsync(() -> {
            log.info("thenRunAsync 执行，线程：{}", Thread.currentThread().getId());
        }, EXECUTOR);
        runFuture.get();

        // thenAcceptAsync：能感知上一步结果，无返回值
        CompletableFuture<Void> acceptFuture = CompletableFuture.supplyAsync(() -> {
            log.info("任务 2 执行，线程：{}", Thread.currentThread().getId());
            return 20;
        }, EXECUTOR).thenAcceptAsync(res -> {
            log.info("thenAcceptAsync 获取到上一步结果：{}，线程：{}", res, Thread.currentThread().getId());
        }, EXECUTOR);
        acceptFuture.get();

        // thenApplyAsync：能感知上一步结果，有返回值
        CompletableFuture<Integer> applyFuture = CompletableFuture.supplyAsync(() -> {
            log.info("任务 3 执行，线程：{}", Thread.currentThread().getId());
            return 30;
        }, EXECUTOR).thenApplyAsync(res -> {
            log.info("thenApplyAsync 获取到上一步结果：{}，线程：{}", res, Thread.currentThread().getId());
            return res + 1;
        }, EXECUTOR);
        log.info("thenApplyAsync 最终结果：{}", applyFuture.get());
    }

    /**
     * P200 两任务组合 - 都要完成：thenCombine / thenAcceptBoth / runAfterBoth
     */
    @Test
    public void testBothDone() throws ExecutionException, InterruptedException {
        CompletableFuture<Integer> future01 = CompletableFuture.supplyAsync(() -> {
            log.info("任务 1 线程：{}", Thread.currentThread().getId());
            log.info("任务 1 结束");
            return 10;
        }, EXECUTOR);

        CompletableFuture<Integer> future02 = CompletableFuture.supplyAsync(() -> {
            log.info("任务 2 线程：{}", Thread.currentThread().getId());
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("任务 2 结束");
            return 20;
        }, EXECUTOR);

        // 1. 感知两个任务结果，有返回值
        CompletableFuture<Integer> combineFuture = future01.thenCombineAsync(future02, (f1, f2) -> {
            log.info("thenCombineAsync 结果 1：{}，结果 2：{}", f1, f2);
            return f1 + f2;
        }, EXECUTOR);

        // 2. 感知两个任务结果，无返回值
        future01.thenAcceptBothAsync(future02, (f1, f2) -> {
            log.info("thenAcceptBothAsync 结果 1：{}，结果 2：{}", f1, f2);
        }, EXECUTOR);

        // 3. 不感知两个任务结果，无返回值
        future01.runAfterBothAsync(future02, () -> {
            log.info("runAfterBothAsync 执行，线程：{}", Thread.currentThread().getId());
        }, EXECUTOR);

        log.info("两任务组合最终结果：{}", combineFuture.get());
    }

    /**
     * P201 两任务组合 - 一个完成：applyToEither / acceptEither / runAfterEither
     */
    @Test
    public void testOneDone() throws ExecutionException, InterruptedException {
        CompletableFuture<Integer> future01 = CompletableFuture.supplyAsync(() -> {
            log.info("任务 1 开始");
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("任务 1 结束");
            return 10;
        }, EXECUTOR);

        CompletableFuture<Integer> future02 = CompletableFuture.supplyAsync(() -> {
            log.info("任务 2 开始");
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("任务 2 结束");
            return 20;
        }, EXECUTOR);

        // 1. 感知先完成任务的返回值，有返回值
        CompletableFuture<Integer> applyFuture = future01.applyToEitherAsync(future02, res -> {
            log.info("applyToEitherAsync 感知到先完成的结果：{}", res);
            return res + 1;
        }, EXECUTOR);

        // 2. 感知先完成任务的返回值，无返回值
        future01.acceptEitherAsync(future02, res -> {
            log.info("acceptEitherAsync 感知到先完成的结果：{}", res);
        }, EXECUTOR);

        // 3. 不感知结果，无返回值
        future01.runAfterEitherAsync(future02, () -> {
            log.info("runAfterEitherAsync 执行");
        }, EXECUTOR);

        log.info("一任务完成后组合结果：{}", applyFuture.get());
    }

    /**
     * P202 多任务组合：allOf 等待全部完成，anyOf 等待任意一个完成
     */
    @Test
    public void testAllOfAndAnyOf() throws ExecutionException, InterruptedException {
        CompletableFuture<String> futureImg = CompletableFuture.supplyAsync(() -> {
            log.info("查询商品的图片信息");
            return "img.jpg";
        }, EXECUTOR);

        CompletableFuture<String> futureAttr = CompletableFuture.supplyAsync(() -> {
            log.info("查询商品的属性信息");
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "黑色；6G+128G";
        }, EXECUTOR);

        CompletableFuture<String> futureDesc = CompletableFuture.supplyAsync(() -> {
            log.info("查询商品的介绍信息");
            return "华为手机";
        }, EXECUTOR);

        // 1. 全部完成
        CompletableFuture<Void> allOf = CompletableFuture.allOf(futureImg, futureAttr, futureDesc);
        allOf.get();
        log.info("allOf 全部完成，图片：{}，属性：{}，介绍：{}", futureImg.get(), futureAttr.get(), futureDesc.get());

        // 2. 任意一个完成
        CompletableFuture<Object> anyOf = CompletableFuture.anyOf(futureImg, futureAttr, futureDesc);
        log.info("anyOf 任意一个完成：{}", anyOf.get());
    }
}
