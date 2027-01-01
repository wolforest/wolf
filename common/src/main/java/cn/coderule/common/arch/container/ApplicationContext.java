package cn.coderule.common.arch.container;

import cn.coderule.common.lang.exception.lang.ClassNotFoundException;
import cn.coderule.common.util.collection.CollectionUtil;
import cn.coderule.common.util.collection.MapUtil;
import cn.coderule.common.util.lang.text.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.Getter;
import lombok.Setter;

public class ApplicationContext implements Context {
    public static final String DEFAULT_NAMESPACE = "DEFAULT";

    @Getter @Setter
    private boolean throwOnNotFound;
    @Getter @Setter
    private String defaultNamespace;
    /**
     * context map:
     *   namespace ->  key -> [Object, Object, ...]
     */
    private final ConcurrentMap<String, ConcurrentMap<String, Set<Object>>> contextMap;

    public ApplicationContext() {
        this(DEFAULT_NAMESPACE);
    }

    public ApplicationContext(String defaultNamespace) {
        this.contextMap = new ConcurrentHashMap<>();
        this.defaultNamespace = defaultNamespace;
        this.throwOnNotFound = true;
    }

    public ApplicationContext throwOnNotFound(boolean throwOnNotFound) {
        this.throwOnNotFound = throwOnNotFound;
        return this;
    }

    public void registerAll(Map<String, Set<Object>> beanMap) {
        registerAll(beanMap, defaultNamespace);
    }

    public void registerAll(Map<String, Set<Object>> beanMap, String namespace) {
        ConcurrentMap<String, Set<Object>> targetMap = getBeanMap(namespace);
        targetMap.putAll(beanMap);
    }

    public void register(Object o) {
        register(o, defaultNamespace);
    }

    public void register(Object o, String namespace) {
        addBean(o.getClass().getName(), o, namespace);
    }

    public void register(Object o, Class<?> clazz) {
        register(o, clazz, defaultNamespace);
    }

    public void register(Object o, Class<?> clazz, String namespace) {
        addBean(clazz.getName(), o, namespace);
    }

    public <T> T getBean(Class<T> clazz) {
        return getBean(clazz, defaultNamespace);
    }

    public <T> T getBean(Class<T> clazz, String namespace) {
        Optional<T> bean = lookup(clazz, namespace);
        return bean.orElseGet(() -> notFound(clazz));
    }

    /**
     * Finds a bean without throwing, whatever {@code throwOnNotFound} is set to: an absent
     * bean or a type mismatch both come back as an empty {@code Optional}. A blank namespace
     * still throws — that is a caller bug, not a missing bean.
     */
    public <T> Optional<T> findBean(Class<T> clazz) {
        return findBean(clazz, defaultNamespace);
    }

    /**
     * Finds a bean inside one namespace without throwing, whatever {@code throwOnNotFound}
     * is set to: an absent bean or a type mismatch both come back as an empty
     * {@code Optional}. A blank namespace still throws — that is a caller bug, not a
     * missing bean.
     */
    public <T> Optional<T> findBean(Class<T> clazz, String namespace) {
        return lookup(clazz, namespace);
    }

    /**
     * Lists every bean registered for the type in the default namespace: an unmodifiable
     * snapshot, in no particular order (the backing set is concurrent), of the key's beans
     * that are instances of {@code clazz}. A plural lookup has no "not found" state: an
     * absent key or namespace comes back as an empty list, and {@code throwOnNotFound}
     * does not apply. A blank namespace still throws — that is a caller bug, not an empty
     * result.
     */
    public <T> List<T> getBeanList(Class<T> clazz) {
        return getBeanList(clazz, defaultNamespace);
    }

    /**
     * Lists every bean registered for the type inside one namespace, with the same
     * semantics as {@link #getBeanList(Class)}: unmodifiable snapshot, unordered, empty
     * list when nothing is registered, {@code throwOnNotFound} not applied.
     */
    public <T> List<T> getBeanList(Class<T> clazz, String namespace) {
        ConcurrentMap<String, Set<Object>> namespaceMap = contextMap.get(normalize(namespace));
        Set<Object> set = null == namespaceMap ? null : namespaceMap.get(clazz.getName());

        if (CollectionUtil.isEmpty(set)) {
            return List.of();
        }

        List<T> beans = new ArrayList<>(set.size());
        for (Object bean : set) {
            if (clazz.isInstance(bean)) {
                beans.add(clazz.cast(bean));
            }
        }
        return List.copyOf(beans);
    }

    public ConcurrentMap<String, Set<Object>> getBeanMap() {
        return getBeanMap(defaultNamespace);
    }

    public ConcurrentMap<String, Set<Object>> getBeanMap(String namespace) {
        return contextMap.computeIfAbsent(
            normalize(namespace),
            _ -> new ConcurrentHashMap<>()
        );
    }

    public void merge(ApplicationContext subContext) {
        merge(subContext, defaultNamespace);
    }

    public void merge(ApplicationContext subContext, String namespace) {
        ConcurrentMap<String, Set<Object>> subMap = subContext.getBeanMap();
        if (MapUtil.isEmpty(subMap)) {
            return;
        }

        ConcurrentMap<String, Set<Object>> targetMap = getBeanMap(namespace);
        subMap.forEach((className, beans) -> targetMap.computeIfAbsent(
            className,
            _ -> ConcurrentHashMap.newKeySet()
        ).addAll(beans));
    }


    /**
     * The one lookup both {@link #getBean} and {@link #findBean} share: the first bean of
     * the key's set when the set is non-empty and the bean is an instance of {@code clazz},
     * empty otherwise.
     */
    private <T> Optional<T> lookup(Class<T> clazz, String namespace) {
        ConcurrentMap<String, Set<Object>> namespaceMap = contextMap.get(normalize(namespace));
        Set<Object> set = null == namespaceMap ? null : namespaceMap.get(clazz.getName());

        if (CollectionUtil.isEmpty(set)) {
            return Optional.empty();
        }

        Object bean = set.iterator().next();
        return clazz.isInstance(bean) ? Optional.of(clazz.cast(bean)) : Optional.empty();
    }

    private <T> T notFound(Class<T> clazz) {
        if (!throwOnNotFound) {
            return null;
        }

        throw new ClassNotFoundException(clazz.getName());
    }

    private void addBean(String className, Object bean, String namespace) {
        ConcurrentMap<String, Set<Object>> namespaceMap = getBeanMap(namespace);
        namespaceMap.computeIfAbsent(
            className,
            _ -> ConcurrentHashMap.newKeySet()
        ).add(bean);
    }

    private String normalize(String namespace) {
        if (StringUtil.isBlank(namespace)) {
            throw new IllegalArgumentException("namespace can't be blank");
        }

        return namespace.trim();
    }

}
