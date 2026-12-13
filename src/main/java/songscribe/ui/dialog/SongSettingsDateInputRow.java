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

import java.time.Month;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.binding.Property;
import songscribe.binding.ValueProperty;
import songscribe.binding.WritableValue;
import songscribe.dom.MonthNames;
import songscribe.dom.PartialDate;
import songscribe.dom.PersonYears;
import songscribe.ui.binding.Controls;
import songscribe.ui.binding.Timing;
import songscribe.ui.binding.Widgets;
import songscribe.ui.component.NumericRange;
import songscribe.ui.component.NumericTextField;

/**
 * A date-input row (year, month, day). It owns no {@code Bindings} of its own: it takes one from
 * the tab that builds it, so the dialog disposes every binding this row declares.
 *
 * <p>The month combo is <i>valued</i>: it holds {@link MonthChoice} values, so no agreement
 * between list order and month number has to hold.
 *
 * <p>The day combo is indexed, with index {@value #NONE_INDEX} the empty entry meaning "no day".
 */
final class SongSettingsDateInputRow {

    private static final int MAX_YEAR_CHARS = 4;
    private static final int YEAR_FIELD_COLUMNS = 4;
    private static final int DAYS_IN_LONGEST_MONTH = 31;

    static final int NONE_INDEX = 0;

    /**
     * @param month {@code null} for the entry that means "no month"
     */
    private record MonthChoice(@Nullable Month month) {

        static final MonthChoice NONE = new MonthChoice(null);

        static List<MonthChoice> all() {
            return Stream.concat(Stream.of(NONE), Arrays.stream(Month.values()).map(MonthChoice::new)).toList();
        }

        @Override
        public String toString() {
            return month == null ? Strings.get(Strings.MONTH_NONE) : MonthNames.nameOf(month);
        }
    }

    private final Supplier<PersonYears> years;
    private final NumericTextField yearField =
        new NumericTextField(YEAR_FIELD_COLUMNS, this::yearRange, MAX_YEAR_CHARS);
    private final JComboBox<MonthChoice> monthCombo = uneditableCombo(MonthChoice.all());
    private final JComboBox<String> dayCombo = uneditableCombo(dayNames(DAYS_IN_LONGEST_MONTH));

    private final Property<String> year = Controls.text(yearField, Timing.ON_COMMIT);
    private final Property<MonthChoice> month = Controls.item(monthCombo);
    private final Property<@Nullable Integer> day = Controls.itemIndex(dayCombo);

    /**
     * The component names of a row's three controls, each unique within its dialog.
     */
    record Names(String year, String month, String day) {}

    /**
     * The row announces nothing of its own: its getters read the properties, so a caller inside a
     * {@code Bindings.computed} is re-derived when the user edits it. Clearing the year clears the
     * month and day with it, so one gesture notifies three times; a reader that cannot afford the
     * repeats derives through a {@link ValueProperty}.
     *
     * @param years reads the name of the person through a property only
     */
    SongSettingsDateInputRow(Bindings bindings, Names names, Supplier<PersonYears> years) {
        this.years = years;
        yearField.setName(names.year());
        monthCombo.setName(names.month());
        dayCombo.setName(names.day());

        // The month combo is enabled exactly when the year is valid; the day combo
        // additionally needs a month. Both read the year through the property, never
        // off the field, so the derivation records the dependency.
        bindings.bind(
            Widgets.enabled(monthCombo),
            bindings.computed(this::isYearValid)
        );
        bindings.bind(
            Widgets.enabled(dayCombo),
            bindings.computed(() -> dayEnabled(isYearValid(), month.get()))
        );

        bindings.onNotify(year, () -> {
            if (!isYearValid()) {
                month.set(MonthChoice.NONE);
                day.set(NONE_INDEX);
            }
        });

        bindings.onNotify(month, () -> {
            if (month.get().equals(MonthChoice.NONE)) {
                day.set(NONE_INDEX);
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

    private boolean isYearValid() {
        return yearRange().containsValue(year.get());
    }

    private int daysInChosenMonth() {
        var chosenYear = PartialDate.parseYear(year.get());
        var chosenMonth = month.get().month();

        return chosenYear == null || chosenMonth == null
            ? DAYS_IN_LONGEST_MONTH
            : chosenYear.atMonth(chosenMonth).lengthOfMonth();
    }

    private void offerDays(int dayCount) {
        var chosenDay = dayCombo.getSelectedIndex();
        dayCombo.setModel(new DefaultComboBoxModel<>(dayNames(dayCount).toArray(String[]::new)));
        day.set(chosenDay <= dayCount ? chosenDay : NONE_INDEX);
    }

    private static boolean dayEnabled(boolean yearValid, MonthChoice month) {
        return yearValid && !month.equals(MonthChoice.NONE);
    }

    private static List<String> dayNames(int dayCount) {
        var days = new ArrayList<String>(dayCount + 1);
        days.add("");

        for (var i = 1; i <= dayCount; i++) {
            days.add(Integer.toString(i));
        }

        return List.copyOf(days);
    }

    /**
     * Not editable, which makes it a legal subject for {@link Controls#item}.
     */
    private static <E> JComboBox<E> uneditableCombo(List<E> items) {
        var combo = new JComboBox<E>();
        items.forEach(combo::addItem);
        combo.setEditable(false);

        return combo;
    }

    /**
     * @param yearLabel the year field's label, already sized by the caller
     */
    void addTo(JComponent panel, JLabel yearLabel) {
        BaseDialog.addLabeledField(panel, yearLabel, yearField);

        BaseDialog.addLabeledField(
            panel,
            Strings.get(Strings.DIALOG_SONG_SETTINGS_MONTH),
            monthCombo,
            BaseDialog.LabelPosition.LEFT
        );

        BaseDialog.addLabeledField(
            panel,
            Strings.get(Strings.DIALOG_SONG_SETTINGS_DAY),
            dayCombo,
            BaseDialog.LabelPosition.LEFT
        );
    }

    /**
     * The year is written first, so that an unusable one clears the month and day before this
     * method seeds them.
     */
    void setDate(PartialDate date) {
        year.set(date.yearText());

        switch (date) {
            case PartialDate.EmptyDate _, PartialDate.YearOnly _ -> {
                month.set(MonthChoice.NONE);
                day.set(NONE_INDEX);
            }
            case PartialDate.YearMonth(var yearMonth) -> {
                month.set(new MonthChoice(yearMonth.getMonth()));
                day.set(NONE_INDEX);
            }
            case PartialDate.YearMonthDay(var fullDate) -> {
                month.set(new MonthChoice(fullDate.getMonth()));
                day.set(fullDate.getDayOfMonth());
            }
        }
    }

    boolean isDateInRange() {
        return years.get().contains(getDate());
    }

    void clear() {
        setDate(PartialDate.EmptyDate.INSTANCE);
    }

    /**
     * A year that is not four digits gives no date, so a year that is only partly typed gives none.
     * The year may be out of the range that the field accepts. A day that the month does not have
     * is left out.
     */
    PartialDate getDate() {
        var dayIndex = day.get();

        if (dayIndex == null) {
            throw new IllegalStateException("The day combo has no selection");
        }

        var parsedYear = PartialDate.parseYear(year.get());

        if (parsedYear == null) {
            return PartialDate.EmptyDate.INSTANCE;
        }

        var chosenMonth = month.get().month();

        if (chosenMonth == null) {
            return new PartialDate.YearOnly(parsedYear);
        }

        return PartialDate.ofDayInMonth(parsedYear.atMonth(chosenMonth), dayIndex);
    }
}
