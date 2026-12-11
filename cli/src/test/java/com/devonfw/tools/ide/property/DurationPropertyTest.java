package com.devonfw.tools.ide.property;

import java.time.Duration;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.context.IdeTestContext;

/**
 * Test of {@link DurationProperty}.
 */
class DurationPropertyTest extends Assertions {

  @Test
  void testParseIso8601Duration() {

    // arrange
    IdeContext context = new IdeTestContext();
    DurationProperty property = new DurationProperty("--duration", false, null);

    // act
    Duration days = property.parse("P30D", context);
    Duration hoursAndMinutes = property.parse("PT2H30M", context);

    // assert
    assertThat(days).isEqualTo(Duration.ofDays(30));
    assertThat(hoursAndMinutes).isEqualTo(Duration.ofHours(2).plusMinutes(30));
  }

  @Test
  void testParseIntegerAsDays() {

    // arrange
    IdeContext context = new IdeTestContext();
    DurationProperty property = new DurationProperty("--duration", false, null);

    // act
    Duration duration = property.parse("30", context);

    // assert
    assertThat(duration).isEqualTo(Duration.ofDays(30));
  }

  @Test
  void testRejectInvalidDuration() {

    // arrange
    IdeContext context = new IdeTestContext();
    DurationProperty property = new DurationProperty("--duration", false, null);

    // act
    Throwable exception = catchThrowable(() -> property.parse("PT6M10D", context));

    // assert
    assertThat(exception).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testRejectNonPositiveDuration() {

    // arrange
    IdeContext context = new IdeTestContext();
    DurationProperty property = new DurationProperty("--duration", false, null);

    // act
    Throwable zeroIsoDuration = catchThrowable(() -> property.parse("P0D", context));
    Throwable negativeIsoDuration = catchThrowable(() -> property.parse("-P1D", context));
    Throwable zeroDays = catchThrowable(() -> property.parse("0", context));
    Throwable negativeDays = catchThrowable(() -> property.parse("-1", context));

    // assert
    assertThat(zeroIsoDuration).isInstanceOf(IllegalArgumentException.class);
    assertThat(negativeIsoDuration).isInstanceOf(IllegalArgumentException.class);
    assertThat(zeroDays).isInstanceOf(IllegalArgumentException.class);
    assertThat(negativeDays).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testRejectNullDuration() {

    // arrange
    IdeContext context = new IdeTestContext();
    DurationProperty property = new DurationProperty("--duration", false, null);

    // act
    Throwable exception = catchThrowable(() -> property.parse(null, context));

    // assert
    assertThat(exception).isInstanceOf(IllegalArgumentException.class);
  }
}
