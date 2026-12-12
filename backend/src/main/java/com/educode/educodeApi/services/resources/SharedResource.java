package com.educode.educodeApi.services.resources;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicInteger;

public abstract class SharedResource {
    private static final Logger log = LoggerFactory.getLogger(SharedResource.class);

    protected final AtomicInteger referenceCount = new AtomicInteger(1);
    private volatile boolean disposed = false;

    public SharedResource acquire() {
        if (disposed) {
            throw new IllegalStateException("Resource is already disposed");
        }
        int count = referenceCount.incrementAndGet();
        log.trace("Resource acquired, reference count: {}", count);
        return this;
    }

    public void release() {
        int count = referenceCount.decrementAndGet();
        log.trace("Resource released, reference count: {}", count);

        if (count == 0) {
            if (!disposed) {
                disposed = true;
                try {
                    doDispose();
                    onDisposed();
                } catch (Exception e) {
                    log.error("Error disposing resource", e);
                }
            }
        } else if (count < 0) {
            log.warn("Reference count went negative: {}", count);
        }
    }

    protected abstract void doDispose();

    protected void onDisposed() {
    }

    public boolean isDisposed() {
        return disposed;
    }

    public int getReferenceCount() {
        return referenceCount.get();
    }
}
