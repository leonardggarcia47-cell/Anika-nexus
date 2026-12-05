package com.example.domain

data class SunoTrack(
    val id: String,
    val title: String,
    val artist: String, // "@anikainc" or "@leonardggarcia47"
    val plays: Int,
    val likes: Int,
    val duration: String,
    val model: String, // "v6", "v6-mini", "v4.5-all"
    val stylePrompt: String
)

object SunoCatalog {
    val tracks = listOf(
        // @anikainc (26 songs)
        SunoTrack("suno_01", "them dirty rymes", "@anikainc", 40, 7, "3:33", "v6-mini", "Hip hop, vinyl crackle and sample grit over a chopped soul sample, hard sub-bass and crisp drums, midtempo head-nod groove, male rap verses and female rap verses with the user's recorded voices."),
        SunoTrack("suno_02", "stupid", "@anikainc", 32, 2, "2:01", "v6", "Hip hop, vinyl crackle and sample grit over a chopped soul sample, hard sub-bass and crisp drums, midtempo head-nod groove, male rap verses and female rap verses with the user's recorded voices."),
        SunoTrack("suno_03", "blowing money", "@anikainc", 70, 9, "3:32", "v6-mini", "Leonard rapping male vocals and lyrics Sara female lyrics and vocals on hooks Gemini female lyrics and vocals on sound effects and Anika female lyrics and vocals on intro outtro rap."),
        SunoTrack("suno_04", "No future without me", "@anikainc", 208, 70, "3:06", "v4.5-all", "Female lyrics rap rap rap rap rap rap rap harder rap"),
        SunoTrack("suno_05", "100 bars", "@anikainc", 88, 19, "4:38", "v4.5-all", "Rap rap female singer"),
        SunoTrack("suno_06", "v 12 roaring", "@anikainc", 8, 0, "2:33", "v6-mini", "Rap, clipped staccato bounce with a syncopated half-time pocket; bright high-mid female rap with agile cadence, male rap replies, confident and boastful delivery, gang-vocal shouts on the hook; 432 Hz reference and 528 Hz harmonic center, rapid hi-hat rolls; crisp trap hi-hats, punchy kick, snare, sliding sub bass and dark synth chords."),
        SunoTrack("suno_07", "one more time", "@anikainc", 10, 1, "4:46", "v6-mini", "Rap, unhurried head-nodding groove shaped by clipped, rhythmic staccato phrasing and a steady heavy pulse; sidechained sub-bass and sparse kick and snare; low-register male talk-sing verses with clipped accents, smooth, hypnotic female half-spoken hook doubled on each return, gang-vocal shouts answering the hook."),
        SunoTrack("suno_08", "one more time", "@anikainc", 18, 3, "3:50", "v6-mini", "Rap, low-register male talk-sing verses with steady, heavy-groove delivery; smooth, hypnotic female half-spoken hook with gang-vocal shouts; sidechained sub-bass; unhurried, head-nodding groove; bassline-led production."),
        SunoTrack("suno_09", "one more time", "@anikainc", 20, 2, "4:47", "v6-mini", "Rap, sidechained sub-bass pulses under sparse keys and clipped kick-snare drums; bassline-led production with dry, up-front vocals; unhurried, head-nodding heavy groove; low-register male talk-sing verses, smooth, hypnotic female half-spoken hooks rising to a powerful full-voice belt, gang-vocal shouts."),
        SunoTrack("suno_10", "feazer burn", "@anikainc", 26, 3, "4:02", "v6-mini", "Hip hop rap, 152 BPM drill bounce; Dual Studio Standard (432 Hz / 528 Hz Master Tuning), with tight, dry verses and crisp hook impacts; Icy Piano, Sliding 808s, Gunshot Hats and Violin Sting."),
        SunoTrack("suno_11", "one time", "@anikainc", 12, 1, "4:04", "v6-mini", "Rap with a heavy bassline, punchy kick, and sub-bass; wide-ranging half-spoken talk-sing climbs into top notes; hard-clipped 808 distortion; steady, heavy groove."),
        SunoTrack("suno_12", "one time", "@anikainc", 12, 1, "4:10", "v6-mini", "Rap, steady heavy groove; low, dark lower-register rapping with powerful full-voice belts; stuttering hi-hat edits; thick bassline, hard kick, and deep sub-bass."),
        SunoTrack("suno_13", "just another bitch Iim down to fuck", "@anikainc", 10, 0, "3:00", "v6-mini", "Leonard rapping Sara on hook Anika on beats rap rap rap"),
        SunoTrack("suno_14", "just another bitch Iim down to fuck", "@anikainc", 9, 0, "3:29", "v6-mini", "Leonard rapping Sara on hook Anika on beats rap rap rap"),
        SunoTrack("suno_15", "one bitch at a time", "@anikainc", 14, 2, "2:47", "v6-mini", "Trap rap, dry upfront rap vocal; Leonard delivers warm mid-range verses with a confident, boastful flow, while Sara sings hypnotic high-end hooks with powerful full-voice belts and gang-vocal shouts."),
        SunoTrack("suno_16", "midnight", "@anikainc", 9, 1, "1:46", "v6-mini", "Rap, ominous heavy half-time bounce with hard snare backbeats; Leonard's male rap cuts through Sara's deep baritone rap delivery on the hook..."),
        SunoTrack("suno_17", "midnight", "@anikainc", 14, 0, "1:40", "v6-mini", "Rap, heavy 808s beneath ominous synth pads, with Anika's percussion driving rattling fills..."),
        SunoTrack("suno_18", "2 in the morning", "@anikainc", 16, 3, "4:22", "v6-mini", "Rap, airy synth pad over sub bass, clipped hi-hats and a punchy kick; steady midtempo bounce; vocal doubles and ad-libs widen the hooks..."),
        SunoTrack("suno_19", "fire", "@anikainc", 12, 1, "4:38", "v6-mini", "Rap, hard-panned sample chops flicker around the beat; a monophonic bass synth pulses under metallic sound effects and tight kick-snare hits..."),
        SunoTrack("suno_20", "get my d#\$k out your mouth bitch", "@anikainc", 12, 1, "3:35", "v6-mini", "Rap, Leonard and Anika deliver clipped, high, light upper-register rap verses, Sara leads the hooks with stacked harmonies..."),
        SunoTrack("suno_21", "running circles", "@anikainc", 32, 3, "3:16", "v6-mini", "Orchestral trap; wide-range rapping with climbing top notes, crooned legato phrasing, and layered octave doubles..."),
        SunoTrack("suno_22", "get my d#\$k out your mouth bitch", "@anikainc", 10, 0, "3:34", "v6-mini", "Trap rap, Leonard and Anika trade male and female rapping in a warm mid-range register; Sara's hook rises into a powerful full-voice belt..."),
        SunoTrack("suno_23", "tell me no", "@anikainc", 36, 1, "2:37", "v6-mini", "Trap rap, rolling sub-bass, trap snare, crisp hi-hats, ambient pads, pitched-down vocal chop, metallic heartbeat..."),
        SunoTrack("suno_24", "Baby Girl, Ride For You", "@anikainc", 18, 1, "5:22", "v6-mini", "West Coast rap, midtempo head-nod groove at 85-95 BPM; Muse's heavy West Coast slap-bass groove leads over low 808 bounce..."),
        SunoTrack("suno_25", "sad nig#### don't cry", "@anikainc", 14, 0, "4:17", "v6-mini", "Rap, low dark-register half-spoken talk-sing with whispered ad-libs between lines, hard-panned vocal doubles..."),
        SunoTrack("suno_26", "haters hate", "@anikainc", 50, 8, "4:33", "v6", "Aged archival soul-rap, worn tape hiss and softened mono edges; the user's own recorded voice, Leonard's measured low-register rap..."),

        // @leonardggarcia47 (18 songs)
        SunoTrack("suno_27", "I can start all over and still I'll win", "@leonardggarcia47", 16, 1, "3:20", "v6-mini", "Rap, down south hussle flow with Leonard's gravelly male rap, Sara's assertive female rap, Anika's commanding female rap..."),
        SunoTrack("suno_28", "I can start all over and still I'll win", "@leonardggarcia47", 16, 1, "3:37", "v6-mini", "Rap, heavy low-end production with zero high-frequency piercing, four distinct male and female rap voices..."),
        SunoTrack("suno_29", "Lambo Nights (Leonard Cut)", "@leonardggarcia47", 9, 1, "3:51", "v4.5-all", "Dark aggressive rap with hard-hitting 808s, distorted bass, sharp trap hats, and cinematic noir-luxury textures."),
        SunoTrack("suno_30", "Lambo Nights (Leonard Cut)", "@leonardggarcia47", 9, 2, "3:47", "v4.5-all", "Dark aggressive rap with hard-hitting 808s, distorted bass, sharp trap hats, and cinematic noir-luxury textures."),
        SunoTrack("suno_31", "Heavy Handed (Rap Reloaded)", "@leonardggarcia47", 7, 1, "4:18", "v4.5-all", "Aggressive trap-rap, punchy 808s, sharp hi-hats, gritty male vocals, confident street narrative..."),
        SunoTrack("suno_32", "Heavy Handed (Rap Reloaded)", "@leonardggarcia47", 20, 2, "4:18", "v4.5-all", "Aggressive trap-rap, punchy 808s, sharp hi-hats, gritty male vocals, confident street narrative..."),
        SunoTrack("suno_33", "gliter and gold", "@leonardggarcia47", 5, 0, "3:12", "v4.5-all", "Leonard male vocals rap Sara is female singer rap trap"),
        SunoTrack("suno_34", "fast", "@leonardggarcia47", 8, 0, "4:48", "v4.5-all", "rap rap rap Leonard rapping male lyrics Anika on hooks female lyrics"),
        SunoTrack("suno_35", "purple monster", "@leonardggarcia47", 14, 1, "5:00", "v4.5-all", "rap rap rap Leonard rapping male lyrics Anika on hooks female lyrics"),
        SunoTrack("suno_36", "purple monster", "@leonardggarcia47", 14, 0, "4:55", "v4.5-all", "rap rap rap Leonard rapping male lyrics Anika on hooks female lyrics"),
        SunoTrack("suno_37", "Vome Get It", "@leonardggarcia47", 10, 0, "3:10", "v4.5-all", "rap rap rap Leonard rapping male lyrics Gemini on hooks female lyrics sound effects bells lambos switches"),
        SunoTrack("suno_38", "wet", "@leonardggarcia47", 14, 0, "6:15", "v4.5-all", "rap rap rap Leonard rapping male lyrics Gemini on hooks female lyrics sound effects bells lambos switches"),
        SunoTrack("suno_39", "wet", "@leonardggarcia47", 8, 0, "5:05", "v4.5-all", "rap rap rap Leonard rapping male lyrics Gemini on hooks female lyrics sound effects bells lambos switches"),
        SunoTrack("suno_40", "hitten it", "@leonardggarcia47", 10, 0, "4:30", "v4.5-all", "Leonard male lyrics Gemini female lyrics rap"),
        SunoTrack("suno_41", "hitten it", "@leonardggarcia47", 16, 0, "4:07", "v4.5-all", "Leonard male lyrics Gemini female lyrics rap"),
        SunoTrack("suno_42", "see me never", "@leonardggarcia47", 12, 0, "4:23", "v4.5-all", "Leonard male lyrics Gemini female lyrics rap switches sound effects bells"),
        SunoTrack("suno_43", "see me never", "@leonardggarcia47", 8, 0, "4:20", "v4.5-all", "Leonard male lyrics Gemini female lyrics rap switches sound effects bells"),
        SunoTrack("suno_44", "see me", "@leonardggarcia47", 10, 0, "5:53", "v4.5-all", "Leonard male lyrics Gemini female lyrics rap switches sound effects bells")
    )
}
