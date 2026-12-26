package cn.coderule.common.lang.annotation;

/**
 * How much compatibility the callers of a package, type or member may count on, see
 * {@link ApiStability}. The constants go from the most to the least stable one.
 */
public enum Stability {

    /** Covered by the compatibility promise: an incompatible change waits for a deprecation cycle. */
    STABLE,

    /** Works and is tested, but may change or be removed in any release. */
    EXPERIMENTAL,

    /** Not part of the API: for use inside its own area only, it may change or disappear without notice. */
    INTERNAL
}
