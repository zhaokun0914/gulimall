package com.atguigu.gulimall.product;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 命名线程工厂：生成的线程名为 "{namePrefix}-{序号}"，便于日志和监控定位线程归属。
 */
public class NamedThreadFactory implements ThreadFactory {

    private final String namePrefix;
    private final boolean daemon;
    private final AtomicInteger threadNumber = new AtomicInteger(0);
    private final ThreadGroup threadGroup;

    public NamedThreadFactory(String namePrefix) {
        this(namePrefix, false);
    }

    public NamedThreadFactory(String namePrefix, boolean daemon) {
        this.namePrefix = namePrefix;
        this.daemon = daemon;
        SecurityManager securityManager = System.getSecurityManager();
        this.threadGroup = securityManager != null
                ? securityManager.getThreadGroup()
                : Thread.currentThread().getThreadGroup();
    }

    @Override
    public Thread newThread(Runnable r) {
        Thread thread = new Thread(threadGroup, r, namePrefix + "-" + threadNumber.incrementAndGet());
        thread.setDaemon(daemon);
        return thread;
    }
}
