/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.ui.dialog;

import java.awt.Component;
import java.awt.FlowLayout;
import java.time.Month;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.binding.ObservableValue;
import songscribe.binding.Property;
import songscribe.binding.ValueProperty;
import songscribe.binding.WritableValue;
import songscribe.dom.MonthStyle;
import songscribe.dom.PartialDate;
import songscribe.dom.PersonYears;
import songscribe.message.MessageCenter;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.Columns;
import songscribe.ui.component.NumericRange;
import songscribe.ui.component.NumericTextField;

/**
 * A date-input row (year, month, day). It owns no {@code Bindings} of its own: whoever disposes
 * the one that it is given disposes every binding of the row.
 */
final class SongSettingsDateInputRow extends JPanel {

    private static final Columns YEAR_FIELD_COLUMNS = new Columns(PartialDate.YEAR_DIGITS);
    private static final int DAYS_IN_LONGEST_MONTH = 31;

    /**
     * An entry of the month list.
     *
     * @param month {@code null} for the entry that means "no month"
     */
    private record MonthChoice(@Nullable Month month) {

        static final MonthChoice NONE = new MonthChoice(null);

        static List<MonthChoice> all() {
            return Stream.concat(Stream.of(NONE), Arrays.stream(Month.values()).map(MonthChoice::new)).toList();
        }

        @Override
        public String toString() {
            return month == null ? Strings.MONTH_NONE.get() : MonthStyle.FULL.nameOf(month);
        }
    }

    /**
     * An entry of the day list.
     *
     * @param day {@code null} for the entry that means "no day"
     */
    private record DayChoice(@Nullable Integer day) {

        static final DayChoice NONE = new DayChoice(null);

        static List<DayChoice> upTo(int dayCount) {
            return Stream.concat(
                Stream.of(NONE), IntStream.rangeClosed(1, dayCount).mapToObj(DayChoice::new)).toList();
        }

        @Override
        public String toString() {
            return day == null ? "" : day.toString();
        }
    }

    private final Supplier<PersonYears> years;
    private final NumericTextField yearField;
    private final JComboBox<MonthChoice> monthCombo = uneditableCombo(MonthChoice.all());
    private final JComboBox<DayChoice> dayCombo = uneditableCombo(DayChoice.upTo(DAYS_IN_LONGEST_MONTH));
    private final ObservableValue<String> typedYear;
    private final Property<String> year;
    private final Property<MonthChoice> month = Controls.selectedItem(monthCombo);
    private final Property<DayChoice> day = Controls.selectedItem(dayCombo);

    /**
     * The component names of a row's three controls, each unique within its dialog.
     */
    record Names(String year, String month, String day) {}

    /**
     * What tells one row from another.
     *
     * @param years reads the name of the person through a property only. The row recalculates only
     *     when a property that it read changes, so a name read straight from a control would leave
     *     the month and day lists enabled or disabled for the previous name.
     */
    record Spec(Names names, Supplier<PersonYears> years, JLabel yearLabel) {}

    SongSettingsDateInputRow(MessageCenter messageCenter, Bindings bindings, Spec spec) {
        super(new FlowLayout(FlowLayout.LEFT, 0, 0));
        years = spec.years();
        var names = spec.names();
        yearField = new NumericTextField(
            messageCenter, YEAR_FIELD_COLUMNS, this::yearRange, PartialDate.YEAR_DIGITS);
        typedYear = Controls.typedText(yearField);
        year = Controls.text(yearField, Timing.ON_COMMIT);
        setAlignmentX(Component.LEFT_ALIGNMENT);
        yearField.setName(names.year());
        monthCombo.setName(names.month());
        dayCombo.setName(names.day());
        add(LabeledField.beside(spec.yearLabel(), yearField));
        add(LabeledField.beside(Strings.DIALOG_SONG_SETTINGS_MONTH.get(), monthCombo));
        add(LabeledField.beside(Strings.DIALOG_SONG_SETTINGS_DAY.get(), dayCombo));

        // From the year as it is typed, because Swing picks the next control for Tab before the year
        // field commits, and passes over a disabled one.
        bindings.bind(
            Widgets.enabled(monthCombo),
            bindings.computed(() -> isValidYear(typedYear.get()))
        );
        bindings.bind(
            Widgets.enabled(dayCombo),
            bindings.computed(() -> isValidYear(typedYear.get()) && !month.get().equals(MonthChoice.NONE))
        );

        bindings.onNotify(year, () -> {
            if (!isValidYear(year.get())) {
                month.set(MonthChoice.NONE);
                day.set(DayChoice.NONE);
            }
        });

        bindings.onNotify(month, () -> {
            if (month.get().equals(MonthChoice.NONE)) {
                day.set(DayChoice.NONE);
            }
        });

        WritableValue<Integer> offeredDays = this::offerDays;
        bindings.bind(offeredDays, bindings.computed(this::daysInChosenMonth));
    }

    private NumericRange yearRange() {
        var personYears = years.get();

        // A song's date may be absent, so an empty year field stands.
        return new NumericRange(
            new NumericRange.Bounds(personYears.firstYear(), personYears.lastYear()),
            NumericRange.Blank.ACCEPTED
        );
    }

    private boolean isValidYear(String text) {
        var parsedYear = PartialDate.parseYear(text);

        return parsedYear != null && years.get().contains(new PartialDate.YearOnly(parsedYear));
    }

    private int daysInChosenMonth() {
        var chosenYear = PartialDate.parseYear(year.get());
        var chosenMonth = month.get().month();

        return chosenYear == null || chosenMonth == null
            ? DAYS_IN_LONGEST_MONTH
            : chosenYear.atMonth(chosenMonth).lengthOfMonth();
    }

    private void offerDays(int dayCount) {
        var chosenDay = day.get();
        var choices = DayChoice.upTo(dayCount);
        dayCombo.setModel(new DefaultComboBoxModel<>(choices.toArray(DayChoice[]::new)));
        day.set(choices.contains(chosenDay) ? chosenDay : DayChoice.NONE);
    }

    /**
     * Not editable, which makes it a legal subject for {@link Controls#selectedItem}.
     */
    private static <E> JComboBox<E> uneditableCombo(List<E> items) {
        var combo = new JComboBox<E>();
        items.forEach(combo::addItem);
        combo.setEditable(false);

        return combo;
    }

    void setDate(PartialDate date) {
        // The year and the month before the day, because they decide the days that the list offers,
        // and a day that the list does not offer is not set.
        year.set(date instanceof PartialDate.Stated stated ? stated.yearText() : "");

        switch (date) {
            case PartialDate.EmptyDate _, PartialDate.YearOnly _ -> {
                month.set(MonthChoice.NONE);
                day.set(DayChoice.NONE);
            }
            case PartialDate.MonthOfYear(var yearMonth) -> {
                month.set(new MonthChoice(yearMonth.getMonth()));
                day.set(DayChoice.NONE);
            }
            case PartialDate.YearMonthDay(var fullDate) -> {
                month.set(new MonthChoice(fullDate.getMonth()));
                day.set(new DayChoice(fullDate.getDayOfMonth()));
            }
        }
    }

    /**
     * Judges the date that the controls show, which can be a date that {@link #getDate} leaves out.
     */
    boolean isDateInRange() {
        return years.get().contains(shownDate());
    }

    /**
     * @return whether the date was out of the years of the person, and so was cleared
     */
    boolean clearDateOutOfRange() {
        if (isDateInRange()) {
            return false;
        }

        setDate(PartialDate.EmptyDate.INSTANCE);

        return true;
    }

    /**
     * A year that is not {@value PartialDate#YEAR_DIGITS} digits, or that is out of the years of
     * the person, gives no date. A day that the month does not have is left out.
     *
     * <p>A {@code Bindings.computed} that reads this is derived again when the user edits the
     * row. One gesture can cause several derivations, so a reader that cannot afford the repeats
     * derives through a {@link ValueProperty}.
     */
    PartialDate getDate() {
        var date = shownDate();

        return years.get().contains(date) ? date : PartialDate.EmptyDate.INSTANCE;
    }

    private PartialDate shownDate() {
        var parsedYear = PartialDate.parseYear(year.get());

        if (parsedYear == null) {
            return PartialDate.EmptyDate.INSTANCE;
        }

        var chosenMonth = month.get().month();

        if (chosenMonth == null) {
            return new PartialDate.YearOnly(parsedYear);
        }

        var yearMonth = parsedYear.atMonth(chosenMonth);
        var chosenDay = day.get().day();

        return chosenDay == null
            ? new PartialDate.MonthOfYear(yearMonth)
            : PartialDate.ofDayInMonth(yearMonth, chosenDay);
    }
}
