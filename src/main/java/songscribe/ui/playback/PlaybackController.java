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

import java.util.Set;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.Sequence;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.Line;
import songscribe.dom.LyricPosition;
import songscribe.dom.PlayOrder;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.message.notification.PrefsDidChangeNotification;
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
import songscribe.ui.renderer.LineInvariants;
import songscribe.ui.selection.ElementSelection;

/**
 * <h2>Lifecycle</h2>
 * {@link #initialize(MainFrame)} constructs the four playback action constants against one
 * owner frame, and a listener for changes of the preferences; each subscribes itself to the
 * message bus and lives for the process. A caller that replaces them must first have retired the
 * bus they joined.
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
    private static @Nullable HighlightedLines highlightedLines = null;

    @Nullable
    private static ElementSelection activeSelection = null;

    public static PlayStopAction PLAY_STOP_ACTION;
    public static RewindAction REWIND_ACTION;
    public static PlayWithRepeatsAction PLAY_WITH_REPEATS_ACTION;
    public static LoopPlaybackAction LOOP_PLAYBACK_ACTION;

    private PlaybackController() {
    }

    /**
     * Called once per process, by the {@link MainFrame} constructor, before any constant in this
     * class is first referenced. The constants this replaces keep their bus
     * registrations, so a second call must first retire the bus they joined.
     */
    public static void initialize(MainFrame mainFrame) {
        PLAY_STOP_ACTION = PlayStopAction.createAction(mainFrame);
        REWIND_ACTION = RewindAction.createAction(mainFrame);
        PLAY_WITH_REPEATS_ACTION = PlayWithRepeatsAction.createAction(mainFrame);
        LOOP_PLAYBACK_ACTION = LoopPlaybackAction.createAction(mainFrame);
        new PrefsListener();
    }

    /** Lives for the process. */
    private static final class PrefsListener {

        private PrefsListener() {
            MessageSubscription.addProcessListener(this);
        }

        @Handler
        public void prefsDidChange(PrefsDidChangeNotification message) {
            var key = message.getKey();
            var all = key == PrefsKey.ALL;

            if (all || key == PrefsKey.PLAYBACK_VOLUME) {
                MidiController.applyVolumeFromPrefs();
            }

            if (all || CHOSEN_SETTINGS_KEYS.contains(key)) {
                applyPrefsDuringPlayback();
            }
        }
    }

    public static void register(ScoreView score) {
        registeredScore = score;
    }

    public static PlaybackState getState() {
        return state;
    }

    public static boolean isPlaying() {
        return state == PlaybackState.PLAYING;
    }

    /**
     * The playing line and every line that a lyric span holding the playing note reaches, whose
     * syllable and connectors are highlighted while the note plays.
     */
    private record HighlightedLines(int first, int last) {

        boolean contains(int lineIndex) {
            return lineIndex >= first && lineIndex <= last;
        }
    }

    private static void updatePlayingNote(ElementLocation location) {
        var score = registeredScore;

        if (score == null) {
            return;
        }

        var line = score.getSong().getLine(location.lineIndex());
        var noteIndex = location.elementIndex();
        var playing = new LineInvariants.Playing(line, noteIndex, line.precedingGraceNoteIndex(noteIndex));
        var reached = linesReached(LyricPosition.at(line, noteIndex));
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

    /**
     * In every script, the span that holds the playing note is the one it opens, or else the one
     * that covers it.
     */
    private static HighlightedLines linesReached(LyricPosition<Line> playingNote) {
        var playingLineIndex = playingNote.run().index();
        var first = playingLineIndex;
        var last = playingLineIndex;

        for (var script : Script.values()) {
            var chain = playingNote.run().lyricChain(script);
            var opened = chain.lyricSpan(playingNote);
            var span = opened != null ? opened : chain.coveringLyricSpan(playingNote);

            if (span != null) {
                first = Math.min(first, span.opener().run().index());
                last = Math.max(last, span.end().run().index());
            }
        }

        return new HighlightedLines(first, last);
    }

    private static void setPlaying(ScoreView score, int lineIndex, LineInvariants.@Nullable Playing playing) {
        var lineComponent = score.getLineComponent(lineIndex);

        if (lineComponent != null) {
            lineComponent.setPlaying(playing);
        }
    }

    /** Drops the music selection, so the next {@link #play} starts at the beginning of the song. */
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

    /**
     * Exactly the preferences that {@link #chosenSettings} reads. A key that is missing here has no
     * effect on a song that plays, and a key too many interrupts the sounding note for nothing.
     */
    private static final Set<PrefsKey> CHOSEN_SETTINGS_KEYS = Set.of(
        PrefsKey.INSTRUMENT,
        PrefsKey.PLAYBACK_TEMPO,
        PrefsKey.PLAYBACK_NOTE_DURATION,
        PrefsKey.PLAY_WITH_REPEATS
    );

    private static PlaybackSettings chosenSettings() {
        return new PlaybackSettings(
            MidiController.chosenProgram(),
            Prefs.getChoice(PrefsKey.PLAYBACK_TEMPO, PlaybackTempo.class),
            Prefs.getChoice(PrefsKey.PLAYBACK_NOTE_DURATION, PlaybackNoteDuration.class),
            Prefs.getBoolean(PrefsKey.PLAY_WITH_REPEATS) ? PlayOrder.Repeats.TAKEN : PlayOrder.Repeats.NOT_TAKEN
        );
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
     * of the song when nothing is selected — which is also what a rewind leaves behind.
     */
    public static void play() {
        var score = registeredScore;

        if (score == null || !MidiController.isAvailable()) {
            return;
        }

        var noteSelection = score.getSelection();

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
                new LocalizedMessage(Strings.ERROR_PLAYBACK_UNEXPECTED)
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
     * it.
     */
    public static void stop() {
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

    private static SequencePlayer.Passes passesFor(@Nullable ElementSelection noteSelection) {
        var canLoop = noteSelection == null || noteSelection.range().size() > 1;

        return canLoop && Prefs.getBoolean(PrefsKey.LOOP_PLAYBACK)
            ? SequencePlayer.Passes.ENDLESS
            : SequencePlayer.Passes.ONE;
    }

    private static Sequence buildSequenceForSelection(
        Song song,
        @Nullable ElementSelection selection
    ) throws InvalidMidiDataException {
        var start = selection == null ? ElementLocation.SONG_START : selection.startLocation();

        return MidiSequenceBuilder.build(song, chosenSettings(), start);
    }
}
