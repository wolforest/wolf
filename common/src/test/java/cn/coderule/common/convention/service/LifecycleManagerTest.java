package cn.coderule.common.convention.service;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class LifecycleManagerTest {

    /**
     * Records every lifecycle invocation into a shared event log.
     */
    static class RecordingLifecycle implements Lifecycle {
        private final String name;
        private final List<String> events;

        RecordingLifecycle(String name, List<String> events) {
            this.name = name;
            this.events = events;
        }

        @Override
        public void initialize() {
            events.add(name + ":initialize");
        }

        @Override
        public void start() {
            events.add(name + ":start");
        }

        @Override
        public void cleanup() {
            events.add(name + ":cleanup");
        }

        @Override
        public void shutdown() {
            events.add(name + ":shutdown");
        }
    }

    /**
     * Fails on one configured phase, optionally after recording the invocation.
     */
    static class FailingLifecycle implements Lifecycle {
        private final String name;
        private final List<String> events;
        private final String failingPhase;
        private final Exception failure;

        FailingLifecycle(String name, List<String> events, String failingPhase) {
            this.name = name;
            this.events = events;
            this.failingPhase = failingPhase;
            this.failure = new Exception(name + " failed in " + failingPhase);
        }

        private void record(String phase) throws Exception {
            events.add(name + ":" + phase);
            if (failingPhase.equals(phase)) {
                throw failure;
            }
        }

        @Override
        public void initialize() throws Exception {
            record("initialize");
        }

        @Override
        public void start() throws Exception {
            record("start");
        }

        @Override
        public void cleanup() throws Exception {
            record("cleanup");
        }

        @Override
        public void shutdown() throws Exception {
            record("shutdown");
        }
    }

    @Test
    public void initializeInvokesComponentsInRegistrationOrder() throws Exception {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        manager.register(new RecordingLifecycle("first", events));
        manager.register(new RecordingLifecycle("second", events));
        manager.register(new RecordingLifecycle("third", events));

        manager.initialize();

        assertEquals(List.of("first:initialize", "second:initialize", "third:initialize"), events);
    }

    @Test
    public void startInvokesComponentsInRegistrationOrder() throws Exception {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        manager.register(new RecordingLifecycle("first", events));
        manager.register(new RecordingLifecycle("second", events));
        manager.register(new RecordingLifecycle("third", events));

        manager.start();

        assertEquals(List.of("first:start", "second:start", "third:start"), events);
    }

    @Test
    public void cleanupInvokesComponentsInReverseOrder() throws Exception {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        manager.register(new RecordingLifecycle("first", events));
        manager.register(new RecordingLifecycle("second", events));
        manager.register(new RecordingLifecycle("third", events));

        manager.cleanup();

        assertEquals(List.of("third:cleanup", "second:cleanup", "first:cleanup"), events);
    }

    @Test
    public void shutdownInvokesComponentsInReverseOrder() throws Exception {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        manager.register(new RecordingLifecycle("first", events));
        manager.register(new RecordingLifecycle("second", events));
        manager.register(new RecordingLifecycle("third", events));

        manager.shutdown();

        assertEquals(List.of("third:shutdown", "second:shutdown", "first:shutdown"), events);
    }

    @Test
    public void fullLifecycleRunsForwardThenBackward() throws Exception {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        manager.register(new RecordingLifecycle("first", events));
        manager.register(new RecordingLifecycle("second", events));

        manager.initialize();
        manager.start();
        manager.cleanup();
        manager.shutdown();

        assertEquals(
            List.of(
                "first:initialize", "second:initialize",
                "first:start", "second:start",
                "second:cleanup", "first:cleanup",
                "second:shutdown", "first:shutdown"
            ),
            events
        );
    }

    @Test
    public void lifecycleMethodsAreNoOpsWithoutComponents() throws Exception {
        LifecycleManager manager = new LifecycleManager();

        manager.initialize();
        manager.start();
        manager.cleanup();
        manager.shutdown();
    }

    @Test
    public void initializeWrapsFailureAndSkipsRemainingComponents() {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        FailingLifecycle failing = new FailingLifecycle("failing", events, "initialize");
        RecordingLifecycle after = new RecordingLifecycle("after", events);
        manager.register(failing);
        manager.register(after);

        RuntimeException thrown = assertThrows(RuntimeException.class, manager::initialize);

        assertSame(failing.failure, thrown.getCause());
        assertEquals(List.of("failing:initialize"), events);
    }

    @Test
    public void startWrapsFailureAndSkipsRemainingComponents() {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        FailingLifecycle failing = new FailingLifecycle("failing", events, "start");
        RecordingLifecycle after = new RecordingLifecycle("after", events);
        manager.register(failing);
        manager.register(after);

        RuntimeException thrown = assertThrows(RuntimeException.class, manager::start);

        assertSame(failing.failure, thrown.getCause());
        assertEquals(List.of("failing:start"), events);
    }

    @Test
    public void cleanupWrapsFailureAndSkipsRemainingComponents() {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        RecordingLifecycle first = new RecordingLifecycle("first", events);
        FailingLifecycle failing = new FailingLifecycle("failing", events, "cleanup");
        manager.register(first);
        manager.register(failing);

        RuntimeException thrown = assertThrows(RuntimeException.class, manager::cleanup);

        assertSame(failing.failure, thrown.getCause());
        assertEquals(List.of("failing:cleanup"), events);
    }

    @Test
    public void shutdownWrapsFailureAndSkipsRemainingComponents() {
        LifecycleManager manager = new LifecycleManager();
        List<String> events = new ArrayList<>();
        RecordingLifecycle first = new RecordingLifecycle("first", events);
        FailingLifecycle failing = new FailingLifecycle("failing", events, "shutdown");
        manager.register(first);
        manager.register(failing);

        RuntimeException thrown = assertThrows(RuntimeException.class, manager::shutdown);

        assertSame(failing.failure, thrown.getCause());
        assertEquals(List.of("failing:shutdown"), events);
    }

}
