package cn.coderule.common.lang.concurrent.lock;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import cn.coderule.common.lang.exception.SystemException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LockMapTest {

    @Test
    public void test_addLock_creates_lock_for_new_key() {
        LockMap map = new LockMap();

        assertTrue(map.addLock("k1"), "first addLock should create the lock");
    }

    @Test
    public void test_addLock_returns_false_for_existing_key() {
        LockMap map = new LockMap();
        map.addLock("k1");

        assertFalse(map.addLock("k1"), "addLock should not replace an existing lock");
    }

    @Test
    public void test_addLock_with_varargs_adds_all_keys() {
        LockMap map = new LockMap();

        map.addLock("k1", "k2", "k3");

        assertFalse(map.addLock("k1"), "k1 should already exist");
        assertFalse(map.addLock("k2"), "k2 should already exist");
        assertFalse(map.addLock("k3"), "k3 should already exist");
    }

    @Test
    public void test_addLock_with_collection_adds_all_keys() {
        LockMap map = new LockMap();

        map.addLock(List.of("k1", "k2"));

        assertFalse(map.addLock("k1"), "k1 should already exist");
        assertFalse(map.addLock("k2"), "k2 should already exist");
    }

    @Test
    public void test_addLock_with_collection_accepts_empty_collection() {
        LockMap map = new LockMap();

        map.addLock(List.<String>of());
    }

    @Test
    public void test_addLock_with_varargs_throws_on_duplicate_key() {
        LockMap map = new LockMap();
        map.addLock("k1");

        SystemException exception = assertThrows(
                SystemException.class,
                () -> map.addLock("k1", "k2")
        );

        assertTrue(exception.getMessage().contains("k1"), "exception should mention the conflicting key");
    }

    @Test
    public void test_addLock_with_collection_throws_on_duplicate_key() {
        LockMap map = new LockMap();
        map.addLock("k1");

        assertThrows(
                SystemException.class,
                () -> map.addLock(List.of("k1"))
        );
    }

    @Test
    public void test_addLock_with_custom_lock_uses_given_instance() {
        LockMap map = new LockMap();
        ReentrantLock lock = new ReentrantLock();
        lock.lock();

        assertTrue(map.addLock("k1", lock), "adding a custom lock should succeed for a new key");

        // the custom instance is already held by this thread, so tryLock must be reentrant on it
        assertTrue(map.tryLock("k1"), "tryLock should reuse the given lock instance");
        lock.unlock();
        map.unlock("k1");
    }

    @Test
    public void test_addLock_with_custom_lock_returns_false_for_existing_key() {
        LockMap map = new LockMap();
        map.addLock("k1");

        assertFalse(
                map.addLock("k1", new ReentrantLock()),
                "addLock should not replace the existing lock with a custom one"
        );
    }

    @Test
    public void test_tryLock_acquires_lock_for_new_key() {
        LockMap map = new LockMap();

        assertTrue(map.tryLock("k1"), "tryLock should acquire the lock of a new key");
        map.unlock("k1");
    }

    @Test
    public void test_tryLock_is_reentrant_for_same_thread() {
        LockMap map = new LockMap();

        assertTrue(map.tryLock("k1"));
        assertTrue(map.tryLock("k1"), "tryLock should be reentrant on the same thread");

        map.unlock("k1");
        map.unlock("k1");
    }

    @Test
    public void test_tryLock_fails_while_held_by_another_thread() throws Exception {
        LockMap map = new LockMap();
        assertTrue(map.tryLock("k1"));

        assertFalse(tryLockInOtherThread(map, "k1"), "tryLock should fail while the lock is held");

        map.unlock("k1");
    }

    @Test
    public void test_tryLock_does_not_block_other_keys() throws Exception {
        LockMap map = new LockMap();
        assertTrue(map.tryLock("k1"));

        assertTrue(tryLockInOtherThread(map, "k2"), "locks of different keys should be independent");

        map.unlock("k1");
    }

    @Test
    public void test_unlock_releases_lock_for_other_threads() {
        LockMap map = new LockMap();
        assertTrue(map.tryLock("k1"));

        map.unlock("k1");

        assertTrue(map.tryLock("k1"), "unlock should release the lock so it can be acquired again");
        map.unlock("k1");
    }

    @Test
    public void test_unlock_ignores_unlocked_key() {
        LockMap map = new LockMap();
        map.addLock("k1");

        map.unlock("k1");
    }

    @Test
    public void test_unlock_throws_for_missing_key() {
        LockMap map = new LockMap();

        SystemException exception = assertThrows(
                SystemException.class,
                () -> map.unlock("missing")
        );

        assertTrue(exception.getMessage().contains("missing"), "exception should mention the missing key");
    }

    private boolean tryLockInOtherThread(LockMap map, String key) throws InterruptedException {
        AtomicBoolean result = new AtomicBoolean();
        Thread thread = new Thread(() -> {
            boolean locked = map.tryLock(key);
            result.set(locked);
            if (locked) {
                map.unlock(key);
            }
        });
        thread.start();
        thread.join(2000);

        return result.get();
    }
}
