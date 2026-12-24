package cn.coderule.common.util.collection;

import java.util.Arrays;
import org.apache.commons.lang3.ArrayUtils;

/**
 * com.wolf.common.util.collection
 *
 * @author Wingle
 * @since 2020/2/18 7:31 上午
 **/
public class ArrayUtil {

    public static boolean isEmpty(boolean[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(byte[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(char[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(double[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(float[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(int[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(long[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(Object[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static boolean isEmpty(short[] tArray) {
        return ArrayUtils.isEmpty(tArray);
    }

    public static <T> boolean notEmpty(T[] tArray) {
        return ArrayUtils.isNotEmpty(tArray);
    }

    @SafeVarargs
    public static <T> boolean inArray(T t, T... array) {
        return ArrayUtils.contains(array, t);
    }

    @SafeVarargs
    public static <T> boolean notInArray(T t, T... array) {
        return !inArray(t, array);
    }

    // ---------- commons-lang3 thin wrappers: ArrayUtils (more) ----------
    @SafeVarargs
    public static <T> T[] addAll(T[] array1, T... array2) {
        return ArrayUtils.addAll(array1, array2);
    }

    @SafeVarargs
    public static <T> T[] insert(int index, T[] array, T... values) {
        return ArrayUtils.insert(index, array, values);
    }

    public static <T> T[] subarray(T[] array, int startIndexInclusive, int endIndexExclusive) {
        return ArrayUtils.subarray(array, startIndexInclusive, endIndexExclusive);
    }

    public static <T> void reverse(T[] array) {
        ArrayUtils.reverse(array);
    }

    public static <T> void swap(T[] array, int i, int j) {
        ArrayUtils.swap(array, i, j);
    }

    public static <T> int indexOf(T[] array, T valueToFind) {
        return ArrayUtils.indexOf(array, valueToFind);
    }

    public static <T> int lastIndexOf(T[] array, T valueToFind) {
        return ArrayUtils.lastIndexOf(array, valueToFind);
    }

    public static <T> T[] remove(T[] array, int index) {
        return ArrayUtils.remove(array, index);
    }

    public static <T> T[] removeElement(T[] array, T element) {
        return ArrayUtils.removeElement(array, element);
    }

    public static int getLength(Object array) {
        return ArrayUtils.getLength(array);
    }

    public static boolean isSameLength(long[] array1, long[] array2) {
        return ArrayUtils.isSameLength(array1, array2);
    }

    public static String[] nullToEmpty(String[] array) {
        return ArrayUtils.nullToEmpty(array);
    }

    public static Long[] nullToEmpty(Long[] array) {
        return ArrayUtils.nullToEmpty(array);
    }

    // ---------- commons-lang3 thin wrappers: ArrayUtils (primitive contains) ----------
    public static boolean contains(boolean[] array, boolean value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(byte[] array, byte value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(char[] array, char value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(double[] array, double value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(float[] array, float value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(int[] array, int value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(long[] array, long value) {
        return ArrayUtils.contains(array, value);
    }

    public static boolean contains(short[] array, short value) {
        return ArrayUtils.contains(array, value);
    }

    // ---------- JDK streams: primitive max/min, an empty array throws NoSuchElementException ----------
    public static int max(int... values) {
        return Arrays.stream(values).max().getAsInt();
    }

    public static long max(long... values) {
        return Arrays.stream(values).max().getAsLong();
    }

    public static double max(double... values) {
        return Arrays.stream(values).max().getAsDouble();
    }

    public static int min(int... values) {
        return Arrays.stream(values).min().getAsInt();
    }

    public static long min(long... values) {
        return Arrays.stream(values).min().getAsLong();
    }

    public static double min(double... values) {
        return Arrays.stream(values).min().getAsDouble();
    }
}
