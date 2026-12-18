package com.devonfw.tools.ide.property;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

import com.devonfw.tools.ide.context.IdeContext;

/**
 * {@link Property} with {@link #getValueType() value type} {@link Duration}.
 */
public class DurationProperty extends Property<Duration> {

  private static final Pattern DAYS_PATTERN = Pattern.compile("[+-]?\\d+");

  /**
   * The constructor.
   *
   * @param name the {@link #getName() property name}.
   * @param required the {@link #isRequired() required flag}.
   * @param alias the {@link #getAlias() property alias}.
   */
  public DurationProperty(String name, boolean required, String alias) {

    super(name, required, alias);
  }

  @Override
  public Class<Duration> getValueType() {
    return Duration.class;
  }

  /**
   * Parses a positive ISO-8601 duration or an integer number of days.
   *
   * @param valueAsString the duration as string.
   * @param context the {@link IdeContext}.
   * @return the parsed positive duration.
   */
  @Override
  public Duration parse(String valueAsString, IdeContext context) {

    if (valueAsString == null) {
      throw new IllegalArgumentException("Duration for property " + getName() + " must not be null.");
    }

    Duration duration;

    try {
      if (DAYS_PATTERN.matcher(valueAsString).matches()) {
        duration = Duration.ofDays(Long.parseLong(valueAsString));
      } else {
        duration = Duration.parse(valueAsString);
      }
    } catch (DateTimeParseException | NumberFormatException | ArithmeticException e) {
      throw new IllegalArgumentException("Invalid duration '" + valueAsString + "' for property " + getName(), e);
    }

    if (duration.isZero() || duration.isNegative()) {
      throw new IllegalArgumentException("Duration for property " + getName() + " must be positive: " + valueAsString);
    }

    return duration;
  }
}
