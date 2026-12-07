package com.example.model;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;

/**
 * Generic study queue for active-recall sessions with re-queueing and mastered-item tracking.
 *
 * @param <T> type of {@link StudyItem} managed by the session
 */
public class StudyQueue<T extends StudyItem> {

    private final ArrayDeque<T> pendingQueue = new ArrayDeque<>();
    private final HashSet<T> masteredItems = new HashSet<>();
    private T currentItem;
    private int totalCount;
    private int requeueCount;

    public StudyQueue() {
    }

    public StudyQueue(List<T> items) {
        reset(items);
    }

    public final void reset(List<T> items) {
        pendingQueue.clear();
        masteredItems.clear();
        currentItem = null;
        requeueCount = 0;

        if (items != null) {
            pendingQueue.addAll(items);
        }
        totalCount = pendingQueue.size();
    }

    public T next() {
        currentItem = pendingQueue.pollFirst();
        return currentItem;
    }

    public T getCurrent() {
        return currentItem;
    }

    public void markGood() {
        if (currentItem != null) {
            masteredItems.add(currentItem);
        }
    }

    public void markAgain() {
        if (currentItem != null) {
            requeueCount++;
            pendingQueue.addLast(currentItem);
        }
    }

    public int getTotalCount() {
        return totalCount;
    }

    public int getMasteredCount() {
        return masteredItems.size();
    }

    public int getRequeueCount() {
        return requeueCount;
    }

    public double getProgress() {
        if (totalCount == 0) {
            return 1.0;
        }
        int currentPosition = Math.min(getMasteredCount() + 1, totalCount);
        return Math.min(1.0, (double) currentPosition / totalCount);
    }
}
