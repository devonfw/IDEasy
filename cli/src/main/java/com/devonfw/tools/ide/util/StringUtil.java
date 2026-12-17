package com.devonfw.tools.ide.util;

/**
 * Utility for String manipulations.
 */
public class StringUtil {

  /**
   * Returns a new array containing either: - [extraArgs..., args...] if prepend == true, or - [args..., extraArgs...] if prepend == false.
   * <p>
   * Null inputs are treated as empty arrays. The method never returns null.
   *
   * @param args array of strings
   * @param prepend boolean {@code true} if it should prepend, {@code false} if it should append
   * @param extraArgs array of extra args
   * @return the resulting string array.
   */
  public static String[] extendArray(String[] args, boolean prepend, String... extraArgs) {
    int aLen = (args == null) ? 0 : args.length;
    int eLen = (extraArgs == null) ? 0 : extraArgs.length;

    if (aLen == 0) {
      return extraArgs;
    } else if (eLen == 0) {
      return args;
    }

    String[] out = new String[aLen + eLen];

    if (prepend) {
      // [extraArgs..., args...]
      System.arraycopy(extraArgs, 0, out, 0, eLen);
      System.arraycopy(args, 0, out, eLen, aLen);
    } else {
      // [args..., extraArgs...]
      System.arraycopy(args, 0, out, 0, aLen);
      System.arraycopy(extraArgs, 0, out, aLen, eLen);
    }

    return out;
  }

  /**
   * Checks whether a string starts with a given prefix, ignoring the case of both.
   *
   * @param string the string to check, or {@code null}.
   * @param prefix the prefix to look for, or {@code null}.
   * @return {@code true} if {@code string} starts with {@code prefix} ignoring the case, {@code false} otherwise. A {@code null} string never matches, an empty
   *         prefix matches every string.
   */
  public static boolean startsWithIgnoreCase(String string, String prefix) {

    if ((string == null) || (prefix == null)) {
      return false;
    }
    if (prefix.isEmpty()) {
      return true;
    }
    return string.length() >= prefix.length() && string.regionMatches(true, 0, prefix, 0, prefix.length());
  }

}
