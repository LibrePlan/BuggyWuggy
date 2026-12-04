/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.OptionalLong;
import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.attachment.S3BlobStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;

/**
 * The attachment store everything else uses (docs/plan-storage-admin.md): it writes to the
 * active store, reads from the active store and then from the previous one (that still has the
 * copies of before a move until they are removed), and deletes everywhere, also in the target
 * of a running move. A move switches the stores with {@link #switchTo}, with new writes held
 * back for a moment by {@link #withWritesPaused}.
 */
public class RoutingBlobStore implements BlobStore, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(RoutingBlobStore.class);
    /** How long a replaced store stays open for reads that already started. */
    private static final Duration CLOSE_DELAY = Duration.ofMinutes(1);

    private final ReadWriteLock writes = new ReentrantReadWriteLock();
    private volatile BlobStore active;
    private volatile BlobStore previous;
    private volatile BlobStore moveTarget;

    public RoutingBlobStore(BlobStore active, BlobStore previous) {
        this.active = active;
        this.previous = previous;
    }

    public BlobStore active() {
        return active;
    }

    /** Null when no store has old copies. */
    public BlobStore previous() {
        return previous;
    }

    /** The bucket when the attachments are in S3, else null (uploaded backups go there too). */
    public S3BlobStore bucket() {
        return active instanceof S3BlobStore s3 ? s3 : null;
    }

    /** Deletes also go to {@code target} while a move copies to it; null after the move. */
    void moveTarget(BlobStore target) {
        this.moveTarget = target;
    }

    /** Runs {@code work} while no attachment is being written, and holds back new writes until it is done. */
    <T> T withWritesPaused(Callable<T> work) throws Exception {
        writes.writeLock().lock();
        try {
            return work.call();
        } finally {
            writes.writeLock().unlock();
        }
    }

    /** Uses other stores from now on; the replaced ones are closed a little later. */
    void switchTo(BlobStore newActive, BlobStore newPrevious) {
        BlobStore oldActive = active;
        BlobStore oldPrevious = previous;
        BlobStore oldTarget = moveTarget;
        active = newActive;
        previous = newPrevious;
        moveTarget = null;
        for (BlobStore old : new BlobStore[] {oldActive, oldPrevious, oldTarget}) {
            if (old != null && old != newActive && old != newPrevious) {
                closeLater(old);
            }
        }
        log.info("Attachments are stored in {}{}", newActive.location(),
                newPrevious == null ? "" : "; old copies remain in " + newPrevious.location());
    }

    @Override
    public StoredBlob put(String key, InputStream content) throws IOException {
        writes.readLock().lock();
        try {
            return active.put(key, content);
        } finally {
            writes.readLock().unlock();
        }
    }

    @Override
    public Resource get(String key) {
        Resource resource = active.get(key);
        BlobStore old = previous;
        if (old != null && !resource.exists()) {
            Resource copy = old.get(key);
            if (copy.exists()) {
                return copy;
            }
        }
        return resource;
    }

    @Override
    public void delete(String key) {
        active.delete(key);
        BlobStore old = previous;
        if (old != null) {
            old.delete(key);
        }
        BlobStore target = moveTarget;
        if (target != null) {
            target.delete(key);
        }
    }

    @Override
    public OptionalLong usableSpace() {
        return active.usableSpace();
    }

    @Override
    public String location() {
        return active.location();
    }

    @Override
    public void close() {
        for (BlobStore store : new BlobStore[] {active, previous, moveTarget}) {
            close(store);
        }
    }

    static void closeLater(BlobStore store) {
        if (store instanceof AutoCloseable) {
            Thread.ofVirtual().name("close-store").start(() -> {
                try {
                    Thread.sleep(CLOSE_DELAY);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                close(store);
            });
        }
    }

    static void close(BlobStore store) {
        if (store instanceof AutoCloseable closeable) {
            try {
                closeable.close();
            } catch (Exception e) {
                log.warn("Cannot close {}: {}", store.location(), e.toString());
            }
        }
    }
}
