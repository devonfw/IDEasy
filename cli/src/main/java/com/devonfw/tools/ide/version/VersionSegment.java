package com.devonfw.tools.ide.version;

import java.util.Objects;

import com.devonfw.tools.ide.common.CharReader;

/**
 * Represents a single segment of a {@link VersionIdentifier}.
 */
public class VersionSegment implements VersionObject<VersionSegment> {

  /** Pattern to match a any version that matches the prefix. Value is: {@value} */
  public static final String PATTERN_MATCH_ANY_VERSION = "*!";

  /** Pattern to match a {@link VersionPhase#isStable() stable} version that matches the prefix. Value is: {@value} */
  public static final String PATTERN_MATCH_ANY_STABLE_VERSION = "*";

  /** The maximum {@link #getNumber() number} the {@link #getDigits() digits} are clamped to when they overflow the {@code int} range. */
  public static final int MAX_NUMBER = Integer.MAX_VALUE;

  private static final VersionSegment EMPTY = new VersionSegment("", "", "", "", VersionParseMode.DEFAULT);

  private final String separator;

  private final VersionLetters letters;

  private final String pattern;

  private final String digits;

  private final int number;

  private final boolean overflow;

  private VersionSegment next;

  /**
   * The constructor.
   *
   * @param separator the {@link #getSeparator() separator}.
   * @param letters the {@link #getLettersString() letters}.
   * @param digits the {@link #getDigits() digits}.
   */
  VersionSegment(String separator, String letters, String digits) {

    this(separator, letters, digits, "");
  }

  /**
   * The constructor.
   *
   * @param separator the {@link #getSeparator() separator}.
   * @param letters the {@link #getLettersString() letters}.
   * @param digits the {@link #getDigits() digits}.
   * @param pattern the {@link #getPattern() pattern}.
   */
  VersionSegment(String separator, String letters, String digits, String pattern) {

    this(separator, letters, digits, pattern, VersionParseMode.DEFAULT);
  }

  /**
   * The constructor.
   *
   * @param separator the {@link #getSeparator() separator}.
   * @param letters the {@link #getLettersString() letters}.
   * @param digits the {@link #getDigits() digits}.
   * @param pattern the {@link #getPattern() pattern}.
   * @param mode the {@link VersionParseMode}.
   */
  VersionSegment(String separator, String letters, String digits, String pattern, VersionParseMode mode) {

    super();
    this.separator = separator;
    boolean isAnyPattern = PATTERN_MATCH_ANY_VERSION.equals(pattern);
    if (isAnyPattern && letters.isEmpty()) {
      this.letters = VersionLetters.UNSTABLE;
    } else {
      this.letters = VersionLetters.of(letters, mode);
    }
    if (!pattern.isEmpty() && !isAnyPattern
        && !PATTERN_MATCH_ANY_STABLE_VERSION.equals(pattern)) {
      throw new IllegalArgumentException("Invalid pattern: " + pattern);
    }
    this.pattern = pattern;
    this.digits = digits;
    if (this.digits.isEmpty()) {
      this.number = -1;
      this.overflow = false;
    } else {
      int parsedNumber;
      boolean overflowed;
      try {
        parsedNumber = Integer.parseInt(this.digits);
        overflowed = false;
      } catch (NumberFormatException e) {
        // the digits do not fit into an int, so clamping the number to MAX_NUMBER is here the solution
        parsedNumber = MAX_NUMBER;
        overflowed = true;
      }
      this.number = parsedNumber;
      this.overflow = overflowed;
    }
    if (EMPTY != null) {
      assert (!this.letters.isEmpty() || !this.digits.isEmpty() || !this.separator.isEmpty()
          || !this.pattern.isEmpty());
    }
  }

  private VersionSegment(VersionSegment next, String separator, VersionLetters letters, String digits, int number, String pattern) {
    super();
    this.next = next;
    this.separator = separator;
    this.letters = letters;
    this.pattern = pattern;
    this.digits = digits;
    this.number = number;
    this.overflow = false;
  }

  /**
   * @return the separator {@link String} (e.g. "." or "-") or the empty {@link String} ("") for none.
   */
  public String getSeparator() {

    return this.separator;
  }

  /**
   * @return the letters or the empty {@link String} ("") for none. In canonical {@link VersionIdentifier}s letters indicate the development phase (e.g. "pre",
   *     "rc", "alpha", "beta", "milestone", "test", "dev", "SNAPSHOT", etc.). However, letters are technically any
   *     {@link Character#isLetter(char) letter characters} and may also be something like a code-name (e.g. "Cupcake", "Donut", "Eclair", "Froyo",
   *     "Gingerbread", "Honeycomb", "Ice Cream Sandwich", "Jelly Bean" in case of Android internals). Please note that in such case it is impossible to
   *     properly decide which version is greater than another versions. To avoid mistakes, the comparison supports a strict mode that will let the comparison
   *     fail in such case. However, by default (e.g. for {@link Comparable#compareTo(Object)}) the default {@link String#compareTo(String) string comparison}
   *     (lexicographical) is used to ensure a natural order.
   * @see #getPhase()
   */
  public String getLettersString() {

    return this.letters.getLetters();
  }

  /**
   * @return the {@link VersionLetters}.
   */
  public VersionLetters getLetters() {

    return this.letters;
  }

  /**
   * @return the {@link VersionPhase} for the {@link #getLettersString() letters}. Will be {@link VersionPhase#UNDEFINED} if unknown and hence never
   *     {@code null}.
   * @see #getLettersString()
   */
  public VersionPhase getPhase() {

    return this.letters.getPhase();
  }

  /**
   * @return the digits or the empty {@link String} ("") for none. This is the actual {@link #getNumber() number} part of this {@link VersionSegment}. So the
   *     {@link VersionIdentifier} "1.0.001" will have three segments: The first one with "1" as digits, the second with "0" as digits, and a third with "001"
   *     as digits. You can get the same value via {@link #getNumber()} but this {@link String} representation will preserve leading zeros.
   */
  public String getDigits() {

    return this.digits;
  }

  /**
   * @return the {@link #getDigits() digits} and integer number. Will be {@code -1} if no {@link #getDigits() digits} are present.
   */
  public int getNumber() {

    return this.number;
  }

  /**
   * @return {@code true} if the {@link #getNumber() number} was clamped to {@link #MAX_NUMBER} because the {@link #getDigits() digits} overflow the {@code int}
   *     range. In this case the {@link #getNumber() number} alone is not enough to compare this segment against another one (two different very large values
   *     both clamp to {@link #MAX_NUMBER}) and the {@link #getDigits() digits} have to be used instead.
   */
  public boolean isOverflow() {

    return this.overflow;
  }

  /**
   * @return the potential pattern that is {@link #PATTERN_MATCH_ANY_STABLE_VERSION}, {@link #PATTERN_MATCH_ANY_VERSION}, or for no pattern the empty
   *     {@link String}.
   */
  public String getPattern() {

    return this.pattern;
  }

  /**
   * @return {@code true} if {@link #getPattern() pattern} is NOT {@link String#isEmpty() empty}.
   */
  public boolean isPattern() {

    return !this.pattern.isEmpty();
  }

  /**
   * @return the next {@link VersionSegment} or {@code null} if this is the tail of the {@link VersionIdentifier}.
   */
  public VersionSegment getNextOrNull() {

    return this.next;
  }

  /**
   * @return the next {@link VersionSegment} or the {@link #ofEmpty() empty segment} if this is the tail of the {@link VersionIdentifier}.
   */
  public VersionSegment getNextOrEmpty() {

    if (this.next == null) {
      return EMPTY;
    }
    return this.next;
  }

  /**
   * @return {@code true} if this is the empty {@link VersionSegment}, {@code false} otherwise.
   */
  public boolean isEmpty() {

    return (this == EMPTY);
  }

  /**
   * A valid {@link VersionSegment} has to meet the following requirements:
   * <ul>
   * <li>The {@link #getSeparator() separator} may not be {@link String#length() longer} than a single character (e.g.
   * ".-_1" or "--1" are not considered valid).</li>
   * <li>The {@link #getSeparator() separator} may only contain the characters '.', '-', or '_' (e.g. " 1" or "ö1" are
   * not considered valid).</li>
   * <li>The combination of {@link #getPhase() phase} and {@link #getNumber() number} has to be
   * <li>If the snapshot flag is set for this segment, it must not be combined with digits in the same segment.</li>
   * {@link VersionPhase#isValid(int) valid} (e.g. "pineapple-pen1" or "donut" are not considered valid).</li>
   * </ul>
   */
  @Override
  public boolean isValid() {

    if (!this.pattern.isEmpty()) {
      return false;
    }
    int separatorLen = this.separator.length();
    if (separatorLen > 1) {
      return false;
    } else if (separatorLen == 1) {
      if (!CharReader.isValidSeparator(this.separator.charAt(0))) {
        return false;
      }
    }
    if (this.letters.isSnapshot()) {
      return this.number < 0;
    }
    return this.letters.getPhase().isValid(this.number);
  }

  @Override
  public VersionComparisonResult compareVersion(VersionSegment other) {

    if (other == null) {
      return VersionComparisonResult.GREATER_UNSAFE;
    }

    // Check if one version segment is * or *! while the other has no pattern. If so, no further comparison is needed
    if (this.letters.isEmpty() && isPattern() && !other.letters.isEmpty()) {
      return VersionComparisonResult.GREATER_UNSAFE;
    } else if (other.letters.isEmpty() && other.isPattern() && !this.letters.isEmpty()) {
      return VersionComparisonResult.LESS_UNSAFE;
    }
    // Compare letters and phases
    VersionComparisonResult lettersResult = this.letters.compareVersion(other.letters);
    if (!lettersResult.isEqual()) {
      return lettersResult;
    }
    if (!"_".equals(this.separator) && "_".equals(other.separator)) {
      if ("".equals(this.separator)) {
        return VersionComparisonResult.LESS;
      } else {
        return VersionComparisonResult.GREATER;
      }
    } else if ("_".equals(this.separator) && !"_".equals(other.separator)) {
      if ("".equals(other.separator)) {
        return VersionComparisonResult.GREATER;
      } else {
        return VersionComparisonResult.LESS;
      }
    }

    // Compare version numbers
    if (this.number != other.number) {
      if ((this.number < 0) && isPattern()) {
        return VersionComparisonResult.GREATER_UNSAFE;
      } else if ((other.number < 0) && other.isPattern()) {
        return VersionComparisonResult.LESS_UNSAFE;
      } else if (this.number < other.number) {
        return VersionComparisonResult.LESS;
      } else {
        return VersionComparisonResult.GREATER;
      }
    } else if (this.overflow || other.overflow) {
      // both numbers are equal (e.g. both clamped to MAX_NUMBER) so fall back to comparing the digits to distinguish overflowed values
      int compare = compareDigits(this.digits, other.digits);
      if (compare < 0) {
        return VersionComparisonResult.LESS;
      } else if (compare > 0) {
        return VersionComparisonResult.GREATER;
      } else if (this.separator.equals(other.separator)) {
        return VersionComparisonResult.EQUAL;
      } else {
        return VersionComparisonResult.EQUAL_UNSAFE;
      }
    } else if (this.number < 0 && (isPattern() || other.isPattern())) {
      // Numbers are equal and one of them is a pattern
      if (isPattern() && !other.isPattern()) {
        return VersionComparisonResult.GREATER_UNSAFE;
      } else if (!isPattern() && other.isPattern()) {
        return VersionComparisonResult.LESS_UNSAFE;
      }
      // Both are patterns
      else if (this.pattern.equals(PATTERN_MATCH_ANY_STABLE_VERSION) && other.pattern.equals(PATTERN_MATCH_ANY_VERSION)) {
        return VersionComparisonResult.LESS_UNSAFE;
      } else if (this.pattern.equals(PATTERN_MATCH_ANY_VERSION) && other.pattern.equals(PATTERN_MATCH_ANY_STABLE_VERSION)) {
        return VersionComparisonResult.GREATER_UNSAFE;
      } else if (this.pattern.equals(other.pattern)) {
        return VersionComparisonResult.EQUAL;
      } else {
        return VersionComparisonResult.EQUAL_UNSAFE;
      }
    } else if (this.separator.equals(other.separator)) {
      return VersionComparisonResult.EQUAL;
    } else {
      return VersionComparisonResult.EQUAL_UNSAFE;
    }
  }

  /**
   * Compares two {@link String} by their numeric value (not lexicographically): the value with more significant digits (fewer leading zeros) is larger,
   * otherwise the first digit that differs decides. Used to compare {@link #getDigits() digits} that overflow {@code int} (see {@link #isOverflow()}) and hence
   * cannot be compared via their clamped {@link #getNumber() number}.
   *
   * @param digits1 the first digit {@link String} (must not be {@link String#isEmpty() empty}).
   * @param digits2 the second digit {@link String} (must not be {@link String#isEmpty() empty}).
   * @return a {@code negative}, {@code zero} or {@code positive} integer as {@link Integer#compare(int, int)} comparing the numeric values of the digits.
   */
  private static int compareDigits(String digits1, String digits2) {

    int startIndex1 = 0;
    while (startIndex1 < digits1.length() - 1 && digits1.charAt(startIndex1) == '0') {
      startIndex1++;
    }
    int startIndex2 = 0;
    while (startIndex2 < digits2.length() - 1 && digits2.charAt(startIndex2) == '0') {
      startIndex2++;
    }
    int length1 = digits1.length() - startIndex1;
    int length2 = digits2.length() - startIndex2;
    //Comparison of the length
    if (length1 != length2) {
      return length1 < length2 ? -1 : 1;
    }
    // Comparison, digit by digit
    for (int i = 0; i < length1; i++) {
      if (digits1.charAt(startIndex1 + i) != digits2.charAt(startIndex2 + i)) {
        return digits1.charAt(startIndex1 + i) < digits2.charAt(startIndex2 + i) ? -1 : 1;
      }
    }
    return 0;
  }

  /**
   * Matches a {@link VersionSegment} with a potential {@link #getPattern() pattern} against another {@link VersionSegment}. This operation may not always be
   * symmetric.
   *
   * @param other the {@link VersionSegment} to match against.
   * @return the {@link VersionMatchResult} of the match.
   */
  public VersionMatchResult matches(VersionSegment other) {

    if (other == null) {
      return VersionMatchResult.MISMATCH;
    }
    if (isEmpty() && other.isEmpty()) {
      return VersionMatchResult.MATCH;
    }
    boolean isPattern = isPattern();
    if (isPattern) {
      if (!this.digits.isEmpty()) {
        if (this.number != other.number) {
          return VersionMatchResult.MISMATCH;
        }
      }
      if (!this.separator.isEmpty()) {
        if (!this.separator.equals(other.separator)) {
          return VersionMatchResult.MISMATCH;
        }
      }
    } else {
      if ((this.number != other.number) || !this.separator.equals(other.separator)) {
        return VersionMatchResult.MISMATCH;
      }
    }
    VersionMatchResult result = this.letters.matches(other.letters, isPattern);
    if (isPattern && (result == VersionMatchResult.EQUAL)) {
      if (this.pattern.equals(PATTERN_MATCH_ANY_STABLE_VERSION)) {
        if (other.containsUnstableQualifier()) {
          return VersionMatchResult.MISMATCH;
        }
        return VersionMatchResult.MATCH;
      } else if (this.pattern.equals(PATTERN_MATCH_ANY_VERSION)) {
        return VersionMatchResult.MATCH;
      } else {
        throw new IllegalStateException("Pattern=" + this.pattern);
      }
    }
    return result;
  }

  /**
   * @return {@code true} if this {@link VersionSegment} or any following segment contains an unstable qualifier.
   *     <p>
   *     An unstable qualifier is either:
   *     <ul>
   *       <li>a {@link VersionPhase} (e.g. alpha, beta ...)</li>
   *       <li>a pre-phase</li>
   *       <li>a snapshot flag</li>
   *     </ul>
   */
  protected boolean containsUnstableQualifier() {
    VersionSegment segment = this;
    while (segment != null) {
      if (segment.letters.isUnstable()) {
        return true;
      }
      segment = segment.next;
    }
    return false;
  }

  /**
   * {@link VersionIdentifier#incrementSegment(int, boolean)}  Increments a version} recursively per {@link VersionSegment}.
   *
   * @param digitKeepCount the number of leading {@link VersionSegment}s with {@link VersionSegment#getDigits() digits} to keep untouched. Will be {@code 0}
   *     for the segment to increment and negative for the segments to set to zero.
   * @param keepLetters {@code true} to keep {@link VersionSegment#getLetters() letters} from modified segments, {@code false} to drop them.
   * @return the new {@link VersionSegment}.
   */
  VersionSegment increment(int digitKeepCount, boolean keepLetters) {

    String separator = this.separator;
    VersionLetters letters = this.letters;
    String digits = this.digits;
    int number = this.number;
    String pattern = this.pattern;
    int nextSegmentKeepCount = digitKeepCount;
    if (this.number >= 0) {
      nextSegmentKeepCount--;
    }
    if ((digitKeepCount < 0) || ((digitKeepCount == 0) && (this.number >= 0))) {
      if (!keepLetters) {
        letters = VersionLetters.EMPTY;
      }
      if (number >= 0) {
        if (digitKeepCount == 0) {
          number++;
        } else {
          number = 0;
        }
        int digitsLength = digits.length();
        digits = Integer.toString(number);
        int leadingZeros = digitsLength - digits.length();
        if (leadingZeros > 0) {
          StringBuilder newDigits = new StringBuilder(digits);
          while (leadingZeros > 0) {
            newDigits.insert(0, "0");
            leadingZeros--;
          }
          digits = newDigits.toString();
        }
      } else if (!keepLetters) {
        if (this.next == null) {
          return null;
        }
        return this.next.increment(nextSegmentKeepCount, false);
      }
    }
    VersionSegment nextSegment = null;
    if (this.next != null) {
      nextSegment = this.next.increment(nextSegmentKeepCount, keepLetters);
    }
    return new VersionSegment(nextSegment, separator, letters, digits, number, pattern);
  }

  /**
   * @return the number of {@link VersionSegment}s with {@link VersionSegment#getDigits() digits}.
   */
  int countDigits() {

    int count = 0;
    if (this.number >= 0) {
      count = 1;
    }
    if (this.next != null) {
      count = count + this.next.countDigits();
    }
    return count;
  }

  @Override
  public int hashCode() {

    return Objects.hash(this.digits, this.letters, this.pattern);
  }

  @Override
  public boolean equals(Object obj) {

    if (obj == this) {
      return true;
    } else if (!(obj instanceof VersionSegment)) {
      return false;
    }
    VersionSegment other = (VersionSegment) obj;
    if (!Objects.equals(this.digits, other.digits)) {
      return false;
    } else if (!Objects.equals(this.separator, other.separator)) {
      return false;
    } else if (!Objects.equals(this.letters, other.letters)) {
      return false;
    } else if (!Objects.equals(this.pattern, other.pattern)) {
      return false;
    } else if (!Objects.equals(this.next, other.next)) {
      return false;
    }
    return true;
  }

  @Override
  public String toString() {

    return this.separator + this.letters + this.digits + this.pattern;
  }

  /**
   * @return the {@link #isEmpty() empty} {@link VersionSegment} instance.
   */
  public static VersionSegment ofEmpty() {

    return EMPTY;
  }

  static VersionSegment of(String version) {

    return of(version, VersionParseMode.DEFAULT);
  }

  static VersionSegment of(String version, VersionParseMode mode) {

    CharReader reader = new CharReader(version);
    VersionSegment start = null;
    VersionSegment current = null;
    while (reader.hasNext()) {
      VersionSegment segment = parseSegment(reader, mode);
      if (current == null) {
        start = segment;
      } else {
        current.next = segment;
      }
      current = segment;
    }
    return start;
  }

  private static VersionSegment parseSegment(CharReader reader, VersionParseMode mode) {

    String separator = reader.readSeparator();
    String letters = reader.readLetters();
    String digits = reader.readDigits();
    String pattern = reader.readPattern();
    return new VersionSegment(separator, letters, digits, pattern, mode);
  }

}
