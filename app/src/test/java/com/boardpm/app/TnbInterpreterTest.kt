package com.boardpm.app

import com.boardpm.app.tnb.model.NoteDuration
import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.tnb.model.TnbClef
import com.boardpm.app.tnb.model.TnbInstrument
import com.boardpm.app.tnb.parser.TnbInterpreter
import com.boardpm.app.tnb.score.ScoreEvent
import com.boardpm.app.tnb.tab.TabBeat
import com.boardpm.app.tnb.tab.TabTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TnbInterpreterTest {

    @Test
    fun parsesShebangVariablesTabsPartMediaAndReusesVars() {
        val source = """
            // Comentario ignorado
            #!bass(7/4)

            Estas son las tabs de Money
            ${'$'}intro@tabs{ [A2, G2, D2, A2, Ex, E7~, -] }

            // Override a guitarra con acorde y E/e case-sensitive
            ${'$'}coro@tabs:guitar(4/4){ [E0, e5, (E2, A4, D4), -] }

            ${'$'}audioIntro@audio("audio/intro.mp3")
            ${'$'}diagrama@img:img/mastil.png

            // Partitura hereda clave de Fa del shebang bass
            ${'$'}lineaBajo@part(4/4){ [E2], [G2, B2] }

            Repetimos intro:
            ${'$'}intro
            ${'$'}intro
        """.trimIndent()

        val doc = TnbInterpreter.parse(source, songInstrument = "guitar", songRhythm = "4/4")
        assertEquals(TnbInstrument.BASS, doc.shebangInstrument)
        assertEquals("7/4", doc.shebangRhythm)

        val firstText = doc.blocks[0] as TnbBlock.TextBlock
        assertEquals("Estas son las tabs de Money", firstText.text)

        val intro = doc.blocks[1] as TnbBlock.TabsBlock
        assertEquals("intro", intro.variableName)
        assertEquals(TnbInstrument.BASS, intro.instrument)
        assertEquals("7/4", intro.rhythm)
        assertEquals(7, intro.measures.single().beats.size)
        val dead = (intro.measures.single().beats[4] as TabBeat.Notes).chord.plucks.single()
        assertTrue(dead.isDead)
        assertEquals("x", dead.firstFretDisplay)
        val ring = (intro.measures.single().beats[5] as TabBeat.Notes).chord.plucks.single()
        assertTrue(ring.letRing)
        assertEquals("7", ring.firstFretDisplay)
        assertTrue(intro.measures.single().beats[6] is TabBeat.Rest)

        val coro = doc.blocks[2] as TnbBlock.TabsBlock
        assertEquals(TnbInstrument.GUITAR, coro.instrument)
        assertEquals("4/4", coro.rhythm)
        val chord = (coro.measures.single().beats[2] as TabBeat.Notes).chord
        assertEquals(3, chord.plucks.size)

        val audio = doc.blocks[3] as TnbBlock.AudioBlock
        assertEquals("audioIntro", audio.variableName)
        assertEquals("audio/intro.mp3", audio.relativePath)
        val img = doc.blocks[4] as TnbBlock.ImageBlock
        assertEquals("diagrama", img.variableName)
        assertEquals("img/mastil.png", img.relativePath)

        val part = doc.blocks[5] as TnbBlock.PartBlock
        assertEquals(TnbClef.BASS, part.clef)
        assertEquals(NoteDuration.WHOLE, (part.measures[0].events.single() as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.HALF, (part.measures[1].events[0] as ScoreEvent.Notes).duration)

        assertEquals("Repetimos intro:", (doc.blocks[6] as TnbBlock.TextBlock).text)
        assertEquals(intro, doc.blocks[7])
        assertEquals(intro, doc.blocks[8])
    }

    @Test
    fun reportsSemanticErrorsPerBlockWithoutDroppingRest() {
        val source = """
            Texto valido arriba
            ${'$'}dup@tabs:guitar{ [(E2, E5)] }
            ${'$'}outOfRange@part:G{ [E0, E22] }
            ${'$'}noExiste
            Texto valido abajo
        """.trimIndent()

        val doc = TnbInterpreter.parse(source, songInstrument = "guitar", songRhythm = "4/4")
        assertTrue(doc.blocks[0] is TnbBlock.TextBlock)
        assertTrue((doc.blocks[1] as TnbBlock.ErrorBlock).message.contains("misma cuerda"))
        assertTrue((doc.blocks[2] as TnbBlock.ErrorBlock).message.contains("fuera de rango"))
        assertTrue((doc.blocks[3] as TnbBlock.ErrorBlock).message.contains("no definida"))
        assertEquals("Texto valido abajo", (doc.blocks[4] as TnbBlock.TextBlock).text)
    }

    @Test
    fun supportsStringCountsGrandStaffAndTabTechniques() {
        val source = """
            #!bass(4/4, 5)
            ${'$'}b5@tabs{ [hB0, A5h7, A7p5, E3/5, D7\5, B3] }
            ${'$'}gtrTech@tabs:guitar(4/4, 7){ [/b2, G7b9r7, B8v, E<12>, pA5] }
            ${'$'}grandTreble@part:G{ [B0, E4, B8] }
            ${'$'}grandBass@part:F{ [E2, D5] }
            ${'$'}tooHigh@part:G{ [C9] }
            ${'$'}noStr@tabs{ [<7>] }
        """.trimIndent()

        val doc = TnbInterpreter.parse(source, songInstrument = "guitar", songRhythm = "4/4", songStringCount = 6)
        assertEquals(5, doc.shebangStringCount)

        val b5 = doc.blocks[0] as TnbBlock.TabsBlock
        assertEquals(listOf("G", "D", "A", "E", "B"), b5.stringLabels)
        val b5Beats = b5.measures.single().beats
        val leadHammer = (b5Beats[0] as TabBeat.Notes).chord.plucks.single()
        assertEquals(TabTransition.HAMMER, leadHammer.leadingTech)
        assertEquals("B", leadHammer.stringLabel)
        assertEquals("0", leadHammer.firstFretDisplay)

        val hammerLink = (b5Beats[1] as TabBeat.Notes).chord.plucks.single()
        assertEquals(TabTransition.HAMMER, hammerLink.steps[1].incomingTransition)
        assertEquals("7", hammerLink.steps[1].fretDisplay)

        val slideDown = (b5Beats[4] as TabBeat.Notes).chord.plucks.single()
        assertEquals(TabTransition.SLIDE_DOWN, slideDown.steps[1].incomingTransition)

        val gtr = doc.blocks[1] as TnbBlock.TabsBlock
        assertEquals(listOf("e", "B", "G", "D", "A", "E", "b"), gtr.stringLabels)
        val gtrBeats = gtr.measures.single().beats
        assertEquals(TabTransition.SLIDE_UP, (gtrBeats[0] as TabBeat.Notes).chord.plucks.single().leadingTech)
        val bendRel = (gtrBeats[1] as TabBeat.Notes).chord.plucks.single()
        assertEquals(TabTransition.BEND, bendRel.steps[1].incomingTransition)
        assertEquals(TabTransition.RELEASE, bendRel.steps[2].incomingTransition)
        assertTrue((gtrBeats[2] as TabBeat.Notes).chord.plucks.single().vibrato)
        val harm = (gtrBeats[3] as TabBeat.Notes).chord.plucks.single()
        assertTrue(harm.steps.single().isHarmonic)
        assertEquals("<12>", harm.firstFretDisplay)
        assertEquals(TabTransition.PULL, (gtrBeats[4] as TabBeat.Notes).chord.plucks.single().leadingTech)

        assertTrue((doc.blocks[2] as TnbBlock.PartBlock).useGrandStaff)
        assertTrue((doc.blocks[3] as TnbBlock.PartBlock).useGrandStaff)
        assertTrue((doc.blocks[4] as TnbBlock.ErrorBlock).message.contains("B0 a B8"))
        assertTrue((doc.blocks[5] as TnbBlock.ErrorBlock).message.contains("cuerda"))
    }

    @Test
    fun handlesSustainBeatsAndCrossBarTies() {
        val source = """
            ${'$'}tabTie@tabs:guitar(4/4){ [E0, ~, ~, ~], [~, A3, A3, A2] }
            ${'$'}partTie@part:G(4/4){ [E4, ~, ~, ~], [~, A3, A3, A2] }
            ${'$'}mixed@part:G(4/4){ [E4, ~, A3, A2] }
            ${'$'}badStart@part:G(4/4){ [~, E4, A3, A2] }
            ${'$'}badAfterRest@tabs:guitar(4/4){ [E0, -, ~, E0] }
        """.trimIndent()

        val doc = TnbInterpreter.parse(source)

        val tabTie = doc.blocks[0] as TnbBlock.TabsBlock
        assertEquals(TabBeat.Sustain(1.0), tabTie.measures[0].beats[1])
        assertEquals(TabBeat.Sustain(1.0), tabTie.measures[1].beats[0])

        val partTie = doc.blocks[1] as TnbBlock.PartBlock
        val m1Note = partTie.measures[0].events.single() as ScoreEvent.Notes
        assertEquals(NoteDuration.WHOLE, m1Note.duration)
        assertEquals(4.0, m1Note.beatUnits, 0.001)
        assertFalse(m1Note.tiedFromPrev)
        assertTrue(m1Note.tiedToNext)

        val m2Tied = partTie.measures[1].events[0] as ScoreEvent.Notes
        assertEquals(NoteDuration.QUARTER, m2Tied.duration)
        assertTrue(m2Tied.tiedFromPrev)
        assertFalse(m2Tied.tiedToNext)
        assertEquals('E', m2Tied.chord.pitches.single().step)

        val mixed = doc.blocks[2] as TnbBlock.PartBlock
        val mixedEvents = mixed.measures.single().events
        assertEquals(3, mixedEvents.size)
        assertEquals(NoteDuration.HALF, (mixedEvents[0] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.QUARTER, (mixedEvents[1] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.QUARTER, (mixedEvents[2] as ScoreEvent.Notes).duration)

        assertTrue(doc.blocks[3] is TnbBlock.ErrorBlock)
        assertTrue(doc.blocks[4] is TnbBlock.ErrorBlock)
    }

    @Test
    fun resolvesExplicitBeatDurationsAndRejectsInvalidMeasureSums() {
        val source = """
            // 4/4: E3:3 + A0 (auto = 1), luego corcheas/semicorcheas con 0.5/0.25 y acorde con :2
            ${'$'}partOk@part:G(4/4){ [E4:3, A4], [(E4, G4):2, A4:0.5, B4:0.5, C5:0.25, D5:0.25, -:0.5] }
            // 6/8: :N cuenta pulsos del numerador (6)
            ${'$'}sixEight@part:G(6/8){ [E4:3, G4:3], [E4:2, G4] }
            // Tab con acorde:2 + resto auto
            ${'$'}tabDur@tabs:guitar(4/4){ [(E2, A4, D4):3, E0] }
            // Errores: empieza con '.', suma menor, suma mayor, sin espacio restante, y :N dentro de acorde
            ${'$'}badDot@part:G(4/4){ [E4:.5, A4:3.5] }
            ${'$'}badUnder@part:G(4/4){ [E4:2, A4:1] }
            ${'$'}badOver@part:G(4/4){ [E4:3, A4:2] }
            ${'$'}badZeroRem@tabs:guitar(4/4){ [E0:4, A0] }
            ${'$'}badInChord@tabs:guitar(4/4){ [(E2:2, A4:2)] }
        """.trimIndent()

        val doc = TnbInterpreter.parse(source)

        val partOk = doc.blocks[0] as TnbBlock.PartBlock
        val m1 = partOk.measures[0].events
        assertEquals(NoteDuration.DOTTED_HALF, (m1[0] as ScoreEvent.Notes).duration)
        assertEquals(3.0, m1[0].beatUnits, 0.001)
        assertEquals(NoteDuration.QUARTER, (m1[1] as ScoreEvent.Notes).duration)
        assertEquals(1.0, m1[1].beatUnits, 0.001)

        val m2 = partOk.measures[1].events
        assertEquals(NoteDuration.HALF, (m2[0] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.EIGHTH, (m2[1] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.SIXTEENTH, (m2[3] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.EIGHTH, (m2[5] as ScoreEvent.Rest).duration)

        val sixEight = doc.blocks[1] as TnbBlock.PartBlock
        // In 6/8 (den=8), 3 numerator beats = 1.5 quarters = DOTTED_QUARTER; 2 beats = 1.0 quarter = QUARTER; remaining 4 = HALF
        assertEquals(NoteDuration.DOTTED_QUARTER, (sixEight.measures[0].events[0] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.QUARTER, (sixEight.measures[1].events[0] as ScoreEvent.Notes).duration)
        assertEquals(NoteDuration.HALF, (sixEight.measures[1].events[1] as ScoreEvent.Notes).duration)

        val tabDur = doc.blocks[2] as TnbBlock.TabsBlock
        assertEquals(3.0, tabDur.measures.single().beats[0].beatUnits, 0.001)
        assertEquals(1.0, tabDur.measures.single().beats[1].beatUnits, 0.001)

        assertTrue((doc.blocks[3] as TnbBlock.ErrorBlock).message.contains("dígito"))
        assertTrue((doc.blocks[4] as TnbBlock.ErrorBlock).message.contains("deben sumar 4"))
        assertTrue((doc.blocks[5] as TnbBlock.ErrorBlock).message.contains("excede"))
        assertTrue((doc.blocks[6] as TnbBlock.ErrorBlock).message.contains("quedan tiempos"))
        assertTrue((doc.blocks[7] as TnbBlock.ErrorBlock).message.contains("después del paréntesis"))
    }
}
