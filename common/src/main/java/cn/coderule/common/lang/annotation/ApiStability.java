package cn.coderule.common.lang.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares how much compatibility the callers of a package, type or member may count on.
 *
 * <p>A declaration on a {@code package-info.java} is the default of the whole package tree: a
 * sub-package inherits the level of the nearest package that declares one. A type, or a single
 * member, overrides the default of its package. Being {@code public} in Java says nothing
 * about being API; this annotation does.
 *
 * <p>The levels in {@link Stability} are checked by ArchUnit rules in the tests: every class
 * has a level, {@code INTERNAL} types are only used by {@code INTERNAL} code, and {@code STABLE}
 * API does not expose the less stable types in its signatures.
 *
 * <p>{@code cn.coderule.common} itself declares {@link Stability#EXPERIMENTAL}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.PACKAGE, ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD})
public @interface ApiStability {

    /** the level of the package, type or member */
    Stability value();

    /** the release that gave the element this level; empty when it is not tracked */
    String since() default "";
}
