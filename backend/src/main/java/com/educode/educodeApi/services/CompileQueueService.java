package com.educode.educodeApi.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

@Service
public class CompileQueueService {

    private final int maxConcurrentChecks;

    private final BlockingQueue<Long> inMemoryQueue;

    @Autowired
    public CompileQueueService(@Value("${code.max.concurrent.executions}") int maxConcurrentChecks) {
        this.maxConcurrentChecks = maxConcurrentChecks;
        this.inMemoryQueue = new LinkedBlockingQueue<>();
    }

    public void addToQueue(Long id) {
        inMemoryQueue.add(id);
    }

    public boolean isInTop(Long id) {
        if (inMemoryQueue.isEmpty() || id == null) {
            return false;
        }

        Object[] tempArray = inMemoryQueue.toArray();

        int limit = Math.min(maxConcurrentChecks, tempArray.length);
        for (int i = 0; i < limit; i++) {
            if (id.equals(tempArray[i])) {
                return true;
            }
        }

        return false;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void waitForQueue(Long decisionId) throws InterruptedException {
        long totalTime = 0L;
        while (!isInTop(decisionId)) {
            Thread.sleep(500);
            totalTime += 500;
            if (totalTime > 120000)
                throw new InterruptedException();
        }
    }

    public void removeFromQueue(Long id) {
        inMemoryQueue.remove(id);
    }
}