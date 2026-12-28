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
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.LineHighlights;

/**
 * The playback of the song that a score view shows. A change of the instrument, the tempo, the note
 * duration or Play with repeats reaches the song while it plays. Use it on the event dispatch thread
 * only.
 */
public final class PlaybackController {

    private static final Logger LOG = LoggerFactory.getLogger(PlaybackController.class);

    // Never disposed: it holds only the computed value, which lives as long as the process.
    private static final Bindings PROCESS_BINDINGS = new Bindings();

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
            MidiController.instruments().get().programFor(INSTRUMENT.get()),
            TEMPO.get(),
            NOTE_DURATION.get(),
            PLAY_WITH_REPEATS.get() ? PlayOrder.Repeats.TAKEN : PlayOrder.Repeats.NOT_TAKEN
        ));

    private final ScoreView score;

    private @Nullable Playback playback = null;

    /**
     * Calls nothing on {@code score}, so a score view can build its playback before it is complete.
     */
    public PlaybackController(ScoreView score) {
        this.score = score;
    }

    public boolean isPlaying() {
        return playback != null;
    }

    /**
     * Stops the playback and drops the music selection, so the next Play starts at the beginning
     * of the song.
     */
    public void rewindToBeginning() {
        stop();

        // clearSelection() posts a notification even when nothing is selected.
        if (score.getSelectedElementRange() != null) {
            score.clearSelection();
        }
    }

    /**
     * Stops the song when one plays, and otherwise plays it from the start of the music selection,
     * or from its beginning when nothing is selected. With Loop on, the playback repeats until it is
     * stopped, except from a selection of a single element, which plays once.
     */
    public void togglePlayStop() {
        if (isPlaying()) {
            stop();
        } else {
            play();
        }
    }

    private void play() {
        if (!(MidiController.instruments().get() instanceof MidiController.InstrumentState.Loaded loaded)) {
            throw new IllegalStateException("Play is enabled only while the instruments are loaded");
        }

        try {
            playback = new Playback(loaded.player(), score.getSelectedElementRange());
        } catch (InvalidMidiDataException e) {
            LOG.error("Failed to start playback", e);
            OptionDialogs.showErrorMessage(
                null,
                Strings.ALERT_TITLE_PLAYBACK_ERROR,
                LocalizedMessage.of(Strings.ERROR_PLAYBACK_UNEXPECTED)
            );
            return;
        }

        MessageCenter.post(new PlaybackStateDidChangeNotification(PlaybackState.PLAYING));
    }

    /**
     * The playback has ended when this returns. The music selection stays, so the next Play starts
     * at it. Does nothing when no song plays.
     */
    public void stop() {
        var current = playback;

        if (current != null) {
            current.run.stop();
        }
    }

    private static SequencePlayer.Passes passesFor(@Nullable ElementRangeInLine noteSelection) {
        var canLoop = noteSelection == null || noteSelection.range().size() > 1;

        return canLoop && Prefs.get(PrefsKey.LOOP_PLAYBACK)
            ? SequencePlayer.Passes.ENDLESS
            : SequencePlayer.Passes.ONE;
    }

    /** One playback of the score, from its start to its end. */
    private final class Playback implements SequencePlayer.Use {

        private final ElementLocation start;
        private final SequencePlayer.Passes passes;
        private final SequencePlayer.Run run;
        private final Bindings bindings;

        private Playback(SequencePlayer player, @Nullable ElementRangeInLine noteSelection)
            throws InvalidMidiDataException {
            start = noteSelection == null ? ElementLocation.SONG_START : noteSelection.startLocation();
            passes = passesFor(noteSelection);
            run = player.start(this, buildSequence(), passes);

            // After the sequence is built, which reads the computed value: it reports no change
            // before its first read.
            bindings = new Bindings();
            bindings.onNotify(CHOSEN_SETTINGS, this::applyPrefsDuringPlayback);
        }

        @Override
        public void metaMessageDidArrive(MetaMessage message) {
            var location = ReachedElementMarker.from(message);

            if (location != null) {
                var line = score.getSong().getLine(location.lineIndex());
                score.setPlaying(new LineHighlights.Playing(line, location.elementIndex()));
            }
        }

        @Override
        public void useDidEnd() {
            playback = null;
            bindings.dispose();
            score.setPlaying(null);
            MessageCenter.post(new PlaybackStateDidChangeNotification(PlaybackState.STOPPED));
        }

        private void applyPrefsDuringPlayback() {
            try {
                run.replaceSequence(buildSequence(), passes);
            } catch (InvalidMidiDataException e) {
                LOG.error("Failed to rebuild sequence during playback", e);
                stop();
            }
        }

        private Sequence buildSequence() throws InvalidMidiDataException {
            return MidiSequenceBuilder.build(score.getSong(), CHOSEN_SETTINGS.get(), start);
        }
    }
}
