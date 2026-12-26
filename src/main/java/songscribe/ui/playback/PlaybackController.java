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

package songscribe.ui.playback;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.binding.ObservableValue;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.PlayOrder;
import songscribe.dom.Song;
import songscribe.message.MessageCenter;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.midi.MidiProgram;
import songscribe.midi.MidiSequenceBuilder;
import songscribe.midi.PlaybackNoteDuration;
import songscribe.midi.PlaybackSettings;
import songscribe.midi.PlaybackTempo;
import songscribe.midi.ReachedElementMarker;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.LineHighlights;

/**
 * Controls the playback of the score.
 */
// The playback action constants are @NonNull but populated lazily by initialize() (which
// needs the MainFrame, unavailable at class-load), mirroring the Actions holder. NullAway.Init
// suppresses the "uninitialized field" check; keeping them non-null avoids poisoning call sites.
@SuppressWarnings({
    "NullAway.Init",
    "StaticVariableUsedBeforeInitialization",
    "StaticVariableMayNotBeInitialized",
    "StaticNonFinalField"
})
public final class PlaybackController {

    private static final Logger LOG = LoggerFactory.getLogger(PlaybackController.class);

    private static final SequencePlayer.Use SCORE_USE = new SequencePlayer.Use() {

        @Override
        public void metaMessageDidArrive(MetaMessage message) {
            var location = ReachedElementMarker.from(message);

            if (location != null) {
                updatePlayingNote(location);
            }
        }

        @Override
        public void useDidEnd() {
            // endPlayback() changes the state before it stops the player, so a state that still says
            // PLAYING means that the end came from outside this class.
            if (isPlaying()) {
                stop();
            }
        }
    };

    @Nullable
    private static ScoreView registeredScore = null;

    private static PlaybackState state = PlaybackState.STOPPED;
    private static LineHighlights.@Nullable ReachedLines highlightedLines = null;

    @Nullable
    private static ElementRangeInLine activeSelection = null;

    // Never disposed: the observations live as long as the process.
    private static final Bindings PROCESS_BINDINGS = new Bindings();

    // Kept, because each call of Prefs.property returns a new object, and a computed value observes
    // an object that its last run did not read anew. That would move the observation of the
    // instrument after the one of the Preferences dialog. See observePreferences.
    private static final ObservableValue<MidiProgram> INSTRUMENT = Prefs.property(PrefsKey.INSTRUMENT);
    private static final ObservableValue<PlaybackTempo> TEMPO = Prefs.property(PrefsKey.PLAYBACK_TEMPO);
    private static final ObservableValue<PlaybackNoteDuration> NOTE_DURATION =
        Prefs.property(PrefsKey.PLAYBACK_NOTE_DURATION);
    private static final ObservableValue<Boolean> PLAY_WITH_REPEATS =
        Prefs.property(PrefsKey.PLAY_WITH_REPEATS);

    // The body must read no preference through Prefs.get or MidiController.chosenProgram: a computed
    // value cannot see such a read, so a change would not reach the song that plays.
    private static final ObservableValue<PlaybackSettings> CHOSEN_SETTINGS =
        PROCESS_BINDINGS.computed(() -> new PlaybackSettings(
            MidiController.programFor(INSTRUMENT.get()),
            TEMPO.get(),
            NOTE_DURATION.get(),
            PLAY_WITH_REPEATS.get() ? PlayOrder.Repeats.TAKEN : PlayOrder.Repeats.NOT_TAKEN
        ));

    public static PlayStopAction PLAY_STOP_ACTION;
    public static RewindAction REWIND_ACTION;
    public static PlayWithRepeatsAction PLAY_WITH_REPEATS_ACTION;
    public static LoopPlaybackAction LOOP_PLAYBACK_ACTION;

    private PlaybackController() {
    }

    /**
     * Call it once, before any constant of this class is read. A second call must first retire the
     * message bus that the earlier constants joined.
     */
    public static void initialize(MainFrame mainFrame) {
        PLAY_STOP_ACTION = PlayStopAction.createAction(mainFrame);
        REWIND_ACTION = RewindAction.createAction(mainFrame);
        PLAY_WITH_REPEATS_ACTION = PlayWithRepeatsAction.createAction(mainFrame);
        LOOP_PLAYBACK_ACTION = LoopPlaybackAction.createAction(mainFrame);
        observePreferences();
    }

    /**
     * Must run before any dialog observes {@link PrefsKey#INSTRUMENT}, because the observers of a
     * key run in the order of registration: the sequence that plays is replaced before the
     * Preferences dialog plays its sample of the instrument.
     */
    private static void observePreferences() {
        PROCESS_BINDINGS.onNotify(
            Prefs.property(PrefsKey.PLAYBACK_VOLUME),
            MidiController::applyVolumeFromPrefs);

        PROCESS_BINDINGS.onNotify(CHOSEN_SETTINGS, PlaybackController::applyPrefsDuringPlayback);
        // A computed value observes nothing, and so reports nothing, before its first read.
        CHOSEN_SETTINGS.get();
    }

    public static void register(ScoreView score) {
        registeredScore = score;
    }

    public static boolean isPlaying() {
        return state == PlaybackState.PLAYING;
    }

    private static void updatePlayingNote(ElementLocation location) {
        var score = registeredScore;

        if (score == null) {
            return;
        }

        var line = score.getSong().getLine(location.lineIndex());
        var noteIndex = location.elementIndex();
        var playing = new LineHighlights.Playing(line, noteIndex);
        var reached = playing.linesReached();
        var previous = highlightedLines;

        if (previous != null) {
            for (var index = previous.first(); index <= previous.last(); index++) {
                if (!reached.contains(index)) {
                    setPlaying(score, index, null);
                }
            }
        }

        for (var index = reached.first(); index <= reached.last(); index++) {
            setPlaying(score, index, playing);
        }

        highlightedLines = reached;
    }

    private static void setPlaying(
        ScoreView score,
        int lineIndex,
        LineHighlights.@Nullable Playing playing
    ) {
        var lineComponent = score.getLineComponent(lineIndex);

        if (lineComponent != null) {
            lineComponent.setPlaying(playing);
        }
    }

    /**
     * Drops the music selection, so the next {@link #play} starts at the beginning of the song.
     */
    public static void rewindToBeginning() {
        // Already at the top with nothing selected, so there is nothing left to rewind.
        // This also absorbs the auto-repeat of the keyboard shortcut, which would
        // otherwise re-post the notification several times a second while the key is held.
        if (state == PlaybackState.REWOUND) {
            return;
        }

        endPlayback(PlaybackState.REWOUND);
    }

    /** The next Play starts at the new selection, not the top of the song. Posts nothing. */
    public static void selectionDidChange() {
        if (state == PlaybackState.REWOUND) {
            state = PlaybackState.STOPPED;
        }
    }

    private static void clearPlayingHighlight() {
        var score = registeredScore;
        var previous = highlightedLines;

        if (score != null && previous != null) {
            for (var index = previous.first(); index <= previous.last(); index++) {
                setPlaying(score, index, null);
            }
        }

        highlightedLines = null;
    }

    public static void togglePlayStop() {
        if (state == PlaybackState.PLAYING) {
            stop();
        } else {
            play();
        }
    }

    /**
     * Starts playback at the beginning of the score's music selection, or at the beginning
     * of the song when nothing is selected.
     */
    public static void play() {
        var score = registeredScore;

        if (score == null || !MidiController.isAvailable()) {
            return;
        }

        var noteSelection = score.getSelectedElementRange();

        try {
            SequencePlayer.start(
                SCORE_USE,
                buildSequenceForSelection(score.getSong(), noteSelection),
                passesFor(noteSelection)
            );
        } catch (InvalidMidiDataException e) {
            LOG.error("Failed to start playback", e);
            OptionDialogs.showErrorMessage(
                null,
                Strings.ALERT_TITLE_PLAYBACK_ERROR,
                LocalizedMessage.of(Strings.ERROR_PLAYBACK_UNEXPECTED)
            );
            return;
        }

        // After the start, because the start can end an earlier playback of the score, which drops
        // the selection and leaves the state stopped.
        activeSelection = noteSelection;
        state = PlaybackState.PLAYING;
        MessageCenter.post(new PlaybackStateDidChangeNotification(state));
    }

    /**
     * Leaves the music selection alone so the next {@link #play} resumes at the beginning of
     * it. Also stops the instrument scale.
     */
    public static void stop() {
        ScalePlayer.stop();
        endPlayback(PlaybackState.STOPPED);
    }

    private static void endPlayback(PlaybackState newState) {
        state = newState;
        activeSelection = null;
        SequencePlayer.stop(SCORE_USE);
        clearPlayingHighlight();

        MessageCenter.post(new PlaybackStateDidChangeNotification(state));
    }

    private static void applyPrefsDuringPlayback() {
        if (state != PlaybackState.PLAYING || registeredScore == null) {
            return;
        }

        try {
            SequencePlayer.replaceSequence(
                SCORE_USE,
                buildSequenceForSelection(registeredScore.getSong(), activeSelection),
                passesFor(activeSelection)
            );
        } catch (InvalidMidiDataException e) {
            LOG.error("Failed to rebuild sequence during playback", e);
            stop();
        }
    }

    private static SequencePlayer.Passes passesFor(@Nullable ElementRangeInLine noteSelection) {
        var canLoop = noteSelection == null || noteSelection.range().size() > 1;

        return canLoop && Prefs.get(PrefsKey.LOOP_PLAYBACK)
            ? SequencePlayer.Passes.ENDLESS
            : SequencePlayer.Passes.ONE;
    }

    private static Sequence buildSequenceForSelection(
        Song song,
        @Nullable ElementRangeInLine elementRange
    ) throws InvalidMidiDataException {
        var start = elementRange == null ? ElementLocation.SONG_START : elementRange.startLocation();

        return MidiSequenceBuilder.build(song, CHOSEN_SETTINGS.get(), start);
    }
}
