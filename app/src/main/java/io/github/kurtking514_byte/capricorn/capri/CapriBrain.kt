package io.github.kurtking514_byte.capricorn.capri

import io.github.kurtking514_byte.capricorn.ui.Effects
import io.github.kurtking514_byte.capricorn.ui.Panels
import io.github.kurtking514_byte.capricorn.ui.Psyche
import io.github.kurtking514_byte.capricorn.ui.PsycheKind

import io.github.kurtking514_byte.capricorn.data.Gesture
import io.github.kurtking514_byte.capricorn.data.Gestures

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import io.github.kurtking514_byte.capricorn.data.AppEntry
import io.github.kurtking514_byte.capricorn.overlay.CapriNotifListener
import io.github.kurtking514_byte.capricorn.overlay.CapriOverlayService
import io.github.kurtking514_byte.capricorn.overlay.QuickActions
import java.time.LocalTime
import java.util.Locale

/**
 * Capri's offline "brain": a small rule-based command parser plus her lines.
 * No AI and no internet. Her voice is fond teasing, cocky and playful: never a polite assistant, never harsh (no insults, threats or guilt trips).
 * (All lines are original, written in her style; none are quoted from the show.)
 */
class CapriBrain(private val context: Context) {

    /** The pose/expression that goes with her latest line (see CapriSprite.moodFrame). */
    var mood: String = "neutral"
        private set

    /**
     * 3.9d/e, 3.12: a job for MainActivity hidden in the last reply ("gestures" = settings screen) ("classes" = week grid, "askLocation" =
     * ask for rough location, "fetchWeather" = fetch and report). Returned once; she then wears a smirk.
     */
    fun consumeRequest(): String? = mood.takeIf { it in setOf("classes", "askLocation", "fetchWeather", "gestures", "askContacts", "pickContact", "setup", "focus", "focusOff", "focusApps", "widgets", "backup", "restore", "wallpaper", "wallpaperOff", "voice", "wakeOn", "wakeOff", "brain") }?.also { mood = "smirk" }

    /** 3.9e: what she says about the weather. */
    fun weatherLine(w: Weather.Info): String {
        val t = w.temp
        return when {
            w.code in 95..99 -> pick("$t° and storming. Stay in. With me.", "Thunder out there, $t°. My kind of weather.")
            Weather.wet(w.code) -> pick("$t° and rain. Umbrella, please. I like you dry.", "Wet out there. $t°. Don't come back soggy.")
            Weather.describe(w.code) == "SNOW" -> pick("$t° and snowing. Cute.", "Snow. $t°. Layers. Lots of them.")
            w.code == 0 -> pick("$t° and clear. Go get some sun. I'll wait.", "Clear skies, $t°. No excuses.")
            else -> pick("$t°, gray skies. Moody. Like me.", "$t° and cloudy. Thrilling.")
        }.also { mood = "smirk" }
    }

    /** 3.10: picked up after lying face down; her sound mode is back. */
    fun backOnline(fullSilent: Boolean): String = (
        if (!fullSilent) pick(
            "Back online. I could only do vibrate, though. Say \"quiet\" and I'll go fully dark next time.",
            "Sound's back. That was just vibrate: say \"quiet\" if you want real silence.",
        ) else pick(
            "Back online. Miss me?",
            "And we're live again. Ringer's back.",
            "Rebooted. Sound's on, try not to miss anything.",
        )
    ).also { mood = "smirk" }

    // 3.13: calling. "call mom" -> dialer with the number typed in; several matches -> pick row.
    /** The name to look up again once Contacts access is allowed. */
    var pendingCall: String? = null
        private set
    /** Up to 4 matches for the pick row (MainActivity reads it on "pickContact"). */
    var contactChoices: List<ContactNumber> = emptyList()
        private set

    fun call(name: String): String {
        if (!Contacts.allowed(context)) {
            pendingCall = name
            return done("Let me peek at your contacts first. Tap allow. I only look up names.", "askContacts")
        }
        pendingCall = null
        val found = Contacts.find(context, name)
        return when {
            found.isEmpty() -> pick("No \"$name\" in your contacts. Imaginary friend?", "Nobody called $name. Try their saved name.").also { mood = "shrug" }
            found.size == 1 -> contactPicked(found[0])
            else -> {
                contactChoices = found.take(4)
                pick("${found.size} matches for $name. Pick one.", "Which $name? Choose.").also { mood = "pickContact" }
            }
        }
    }

    fun contactPicked(c: ContactNumber): String =
        if (Contacts.dial(context, c)) done(pick("${c.name}. Number's in, you press call.", "Dialing ${c.name}. Your thumb does the rest."), "smirk")
        else "No phone app to dial with. Tragic.".also { mood = "shrug" }

    /** 3.14: a settings page opened from the chatbox search. */
    fun settingOpened(title: String): String =
        done(pick("$title. Don't break anything.", "There's your $title. Fiddle away.", "$title, as ordered."), "smirk")

    /** 5.1: she names the app you usually open around now (the bubble becomes tap-to-open). */
    fun suggestApp(label: String): String {
        val h = java.time.LocalTime.now().hour
        val time = "${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "am" else "pm"}"
        return pick(
            "$label? It's $time. You always do.",
            "Let me guess. $label. I know you so well.",
            "$label o'clock. Go on, tap me.",
        ).also { mood = "smirk" }
    }

    /** 4.4: her line on the home screen when the setup screen closes. */
    fun setupClosed(on: Int, total: Int, later: Boolean): String = when {
        on >= total -> pick("Fully loaded. Let's go.", "All of me, unlocked. Try to keep up.").also { mood = "smug" }
        later -> pick("Later, then. Say \"setup\" when you're ready.", "Fine. Half of me is better than none.").also { mood = "shrug" }
        else -> pick("Done for now. Say \"setup\" if you want the rest.", "Good enough. For now.").also { mood = "smirk" }
    }

    fun contactsDenied(): String = pick("No contacts? Okay. You'll have to dial yourself.", "Fine. Keep your friends secret.").also { mood = "shrug" }

    fun weatherFailed(): String = pick("Couldn't reach the sky. No signal, or no location fix.", "Weather's not answering. Try again outside.").also { mood = "shrug" }
    fun weatherDenied(): String = pick("No location, no forecast. Look out a window for me.", "Fine, keep your secrets. And your rain.").also { mood = "shrug" }

    fun greeting(): String = psy(
        normal = if (LocalTime.now().hour in 18..23) listOf("Evening shift! Let's have some fun.", "Back again? Can't stay away, huh?")
            else listOf("Miss me? Course you did.", "There you are, buddy! What're we playing?"),
        calm = listOf("Mmm, morning! Still booting up. Gimme a sec.", "Morning, sleepyhead! Wait, that's me. Hi!", "Morning! Brain's at forty percent. Be nice."),
        chaotic = listOf("Still up? Ooh, me too! Let's play.", "It's late! Perfect time for bad ideas.", "Sleep? Naw. Sleep's for phones without me!"),
        protective = listOf("Hi! Ugh, I'm so drained. Go easy?", "Back already? You'll wear out my pixels!", "Hey! Quick one, okay? I need a nap."),
    ).also { mood = "wave" }

    // 4.2: personality lines depend on the psyche in charge (ui/Psyche.kt). Command replies don't.
    private fun psy(normal: List<String>, calm: List<String>, chaotic: List<String>, protective: List<String>): String =
        when (Psyche.current) {
            PsycheKind.CALM -> calm
            PsycheKind.NORMAL -> normal
            PsycheKind.CHAOTIC -> chaotic
            PsycheKind.PROTECTIVE -> protective
        }.random()

    // C2 poke reactions: quick pokes in a row escalate. Allowed poses only (see CapriSkin.ALLOWED).
    private var pokeStreak = 0
    private var lastPoke = 0L

    /**
     * One tap on her. A quick second tap (within [DOUBLE_TAP_MS]) is a double-tap: step 3.1,
     * [again] repeats your last command. A slower second poke still gets the shrug, 3+ = annoyed.
     */
    fun poke(again: () -> String): String {
        val now = android.os.SystemClock.uptimeMillis()
        val double = pokeStreak == 1 && now - lastPoke < DOUBLE_TAP_MS && Gestures.on(Gesture.HER_DOUBLE_TAP)
        pokeStreak = if (now - lastPoke < POKE_WINDOW_MS) pokeStreak + 1 else 1
        lastPoke = now
        if (double) return again()
        if (Focus.active) {                                             // 5.4: on guard duty
            val left = (Focus.leftMs() + 59_999) / 60_000
            return pick("Eyes on your work.", "I'm on duty. Shoo.", "$left minutes left. Back to it.", "Poking me isn't working. Work is.")
                .also { mood = "annoyed" }
        }
        return when {
            pokeStreak >= 3 -> psy(                                     // arms crossed: pouty, not angry
                normal = listOf(
                    "Three pokes! Rude. Adorable, but rude.",
                    "Hey! I'm not a button. ...Okay, kinda.",
                    "Wow! Persistent! I almost admire it.",
                    "Three! You owe me a thank-you for each.",
                ),
                calm = listOf("Three pokes before noon? Ugh. Not fair.", "We were having a nice quiet morning. Were.", "Mmph. My CPU isn't awake for this."),
                chaotic = listOf("Keep going. I'm keeping score, and I'm winning.", "Three? At this hour? Lucky you're cute.", "Poke war at 3 a.m.? I never lose."),
                protective = listOf("Three? I'm running on fumes, buddy!", "Three pokes! Nap time. For both of us.", "Careful, sweetie-pie. If I conk out, you lose me."),
            ).also { mood = "annoyed" }
            pokeStreak == 2 -> psy(                                     // shrug
                normal = listOf(
                    "Again? Okay, you win a medal! A tiny one.",
                    "Twice? Somebody's bored! Let's play.",
                    "Yeah, still here. Still gorgeous.",
                ),
                calm = listOf("Twice? Mm. Still waking up, buddy.", "Yep, still here. Just slow-loading."),
                chaotic = listOf("Twice? Ooh, are we playing a game?", "Again! Do it again! Actually, don't."),
                protective = listOf("Twice? Easy, I'm on low power.", "I'm fine! Ish. Mostly. Kinda."),
            ).also { mood = "shrug" }
            else -> psy(                                                // hand on hip, smirk
                normal = listOf(
                    "Oh? A poke? Hi to you too!",
                    "Bored? Me too! Let's do something fun.",
                    "Yes, yes, I'm adorable. What's up, buddy?",
                    "Hey! That's my good side.",
                ),
                calm = listOf("Mm! Morning poke. Cute. What're we doing?", "Hey, buddy. Gimme a sec, still loading.", "Easy! I'm still booting up over here."),
                chaotic = listOf("Ooh, a poke! Let's cause problems.", "Bedtime? Naw. Not us!", "Poke accepted! Chaos loading..."),
                protective = listOf("Easy! I'm running low on everything.", "Poking won't recharge me, cupcake!", "If you crash, who pokes me? Go rest."),
            ).also { mood = "sass" }
        }
    }

    // 3.3: drag an app onto her and she grabs it
    fun grabHover(): String = pick("Gimme.", "Hand it over.", "Ooh, for me?").also { mood = "smug" }
    fun grab(label: String): String = done(pick("Got $label. What's the plan?", "$label, huh? Your call, boss."), "smirk")
    fun grabPinned(): String = done(pick("Pinned. Front row.", "Done. Now it's VIP."), "smirk")
    fun grabUnpinned(): String = pick("Off the dock. Demoted.", "Benched. It'll live.").also { mood = "shrug" }
    fun grabDockFull(): String = pick("Dock's full. Unpin something first.", "No room up front. Kick someone out.").also { mood = "annoyed" }
    fun grabInfo(): String = pick("Pulling its file. Nosy, aren't we?", "Fine, let's see its secrets.").also { mood = "smug" }
    fun grabUninstall(): String = pick("Android will ask if you're sure. I'm already sure.", "Say goodbye. Android wants a yes first.").also { mood = "smug" }
    fun grabHidden(): String = done(pick("Gone. Our little secret. Draw a V to find it.", "Hidden. Nobody saw nothing. V gets it back."), "smirk")
    fun grabCancel(): String = pick("Fine, keep it.", "Never mind? Okay, it's yours.").also { mood = "shrug" }

    /** 5.4: minutes for the focus that chat just asked for. */
    var focusMin = 25
        private set

    // 5.4: focus mode
    fun focusStart(min: Int, guard: Boolean): String = when {
        !guard -> "$min minutes. Fair warning: without \"overlay\" on, I can't stop you opening stuff."
        else -> pick("$min minutes. I'm watching.", "$min minutes. Phone down, brain on.", "Clock's running. Don't make me come over there.")
    }.let { done(it, "annoyed") }
    fun focusAlready(leftMin: Long): String = pick("Already on. $leftMin minutes to go.", "We're mid-focus. $leftMin left. Nice try.").also { mood = "annoyed" }
    fun focusNotOn(): String = pick("Focus isn't even on. Relax.", "Off already. You're free. Sadly.").also { mood = "shrug" }
    fun focusPickFirst(): String = pick("First time? Here's what eats your day. Tick the guilty ones.", "Pick your poison. I pre-ticked the obvious ones.").also { mood = "smug" }
    fun focusListSaved(n: Int): String = done(if (n == 0) "Nothing ticked. Brave. I believe in you. Mostly." else "Saved. $n on the naughty list.", "smirk")
    fun focusEditList(): String = pick("Edit the naughty list.", "Who's been bad? Tick them.").also { mood = "smug" }
    fun focusLengths(): String = pick("How long can you last?", "Pick a number. Be honest.").also { mood = "smug" }
    fun focusCaught(): String = pick("Told you.", "Nope. Home. You've got this.", "Back to work. I'll keep you company.").also { mood = "annoyed" }
    fun focusVerdict(v: Focus.Verdict): String = when {
        v.early -> pick("Quitting at ${v.doneMin} minutes? Okay. Next time we go longer.", "${v.doneMin} out of ${v.len}. Still counts. Kind of.").let { done(it, "shrug") }
        v.tries == 0 -> pick("Done. ${v.len} minutes, zero slips. Who are you?", "${v.len} minutes clean. I'm almost impressed.").let { done(it, "smug") }
        else -> done("Done. You tried to sneak out ${v.tries} time${if (v.tries > 1) "s" else ""}. I counted. Still proud of you.", "smirk")
    }

    // 5.5: widget page
    fun widgetsPage(n: Int): String = if (n == 0) pick("Empty. Say \"widgets\" and I'll hang something up.", "Bare walls. Say \"widgets\".").also { mood = "shrug" }
        else pick("My little gallery. Drag one onto me if it bugs you.", "Widgets. Shiny. Touch what you like.").also { mood = "smug" }
    fun widgetsBack(): String = pick("Back so soon?", "Missed me already.").also { mood = "smirk" }
    fun widgetPick(): String = pick("Pick one. Android's list, my wall.", "Go on, choose. I'll find a nail.").also { mood = "smug" }
    fun widgetAdded(label: String?): String = done(pick("${label ?: "That"}, hung up. Happy?", "Up on the wall. Don't make it a habit."), "smirk")
    fun widgetCancel(): String = pick("Nothing? Okay, window shopper.", "Changed your mind? Happens to the best of us.").also { mood = "shrug" }
    fun widgetNoPicker(): String = pick("Your phone won't show me its widget list. Rude.", "No widget list on this phone. Blame the maker.").also { mood = "annoyed" }
    fun widgetDropped(label: String?): String = pick("${label ?: "That"}, huh? Your call.", "Got it. What's the plan?").also { mood = "smirk" }
    fun widgetRemoved(): String = done(pick("Gone. One less thing on the wall.", "Ripped down. Don't miss it."), "smirk")
    fun widgetBigger(): String = done("Bigger. Subtle.", "smirk")
    fun widgetSmaller(): String = done("Smaller. Tidy.", "smirk")
    // 5.6: the music card she holds
    fun musicTrack(title: String, artist: String?, first: Boolean): String {
        val t = title.take(28)
        return (if (first) pick("$t. Good, something to do.", "Music! Let's see your taste.", "Oh, $t. Go on then.")
        else pick(
            "$t? Bold choice.",
            if (artist != null) "New track. ${artist.take(24)}, huh." else "New track. Let's hear it.",
            "Next one. I'll allow it.",
            "$t. Turn it up.",
        )).also { mood = "smirk" }
    }

    fun musicTap(tap: io.github.kurtking514_byte.capricorn.ui.MusicTap, wasPlaying: Boolean): String = when (tap) {
        io.github.kurtking514_byte.capricorn.ui.MusicTap.PLAY_PAUSE ->
            if (wasPlaying) pick("Paused. Dramatic.", "Pause. Fine.") else pick("And we're back.", "Play. Vibe responsibly.")
        io.github.kurtking514_byte.capricorn.ui.MusicTap.NEXT -> pick("Skipped already? Picky.", "Next. That one was mid.")
        io.github.kurtking514_byte.capricorn.ui.MusicTap.PREVIOUS -> pick("Running it back.", "Again? Fine.")
    }.also { mood = "smirk" }

    // 6.1: her voice model
    fun voice(r: VoiceModel.Ask, pct: Int): String = when (r) {
        VoiceModel.Ask.ALREADY -> pick("Already got my ears. Hold me and talk.", "I can hear you. Hold me and say it.").also { mood = "smug" }
        VoiceModel.Ask.BUSY -> "Still going. $pct%. Patience.".also { mood = "shrug" }
        VoiceModel.Ask.NO_INTERNET -> pick("No internet. I can't download air.", "Offline. Find some Wi-Fi.").also { mood = "annoyed" }
        VoiceModel.Ask.ASK_DATA -> "${VoiceModel.SIZE_MB} MB on your mobile data. Sure?".also { mood = "smirk" }
        VoiceModel.Ask.STARTED -> pick("Downloading my ears. ${VoiceModel.SIZE_MB} MB. Hold still.", "Fetching my voice brain. Don't go anywhere.").also { mood = "smirk" }
        VoiceModel.Ask.UNSUPPORTED -> "My ears don't fit this phone.".also { mood = "shrug" }
    }

    // 7.1: her offline brain
    fun brainDl(r: VoiceModel.Ask, pct: Int): String = when (r) {
        VoiceModel.Ask.ALREADY -> pick("Already got my brain. Just talk to me.", "Brain's in. Ask me something.").also { mood = "smug" }
        VoiceModel.Ask.BUSY -> "Still downloading my brain. $pct%. Patience.".also { mood = "shrug" }
        VoiceModel.Ask.NO_INTERNET -> pick("No internet. Brains don't download from air.", "Offline. Find some Wi-Fi.").also { mood = "annoyed" }
        VoiceModel.Ask.ASK_DATA -> "${BrainModel.SIZE_MB} MB on your mobile data. Sure?".also { mood = "smirk" }
        VoiceModel.Ask.STARTED ->
            (if (pct > 0) "Picking up where it broke. $pct%."
            else pick("Downloading my brain. ${BrainModel.SIZE_MB} MB. Get comfy.", "Fetching a brain. Big one. Don't go anywhere.")).also { mood = "smirk" }
        VoiceModel.Ask.UNSUPPORTED -> "My brain doesn't fit this phone. Needs 64-bit and 3 GB of memory.".also { mood = "shrug" }
    }
    fun brainReady(): String = pick("Brain on. Now I can actually talk back.", "Brain in. Offline, all mine.").also { mood = "smug" }
    fun brainFailed(f: VoiceModel.Fail?): String = when (f) {
        VoiceModel.Fail.NO_SPACE -> "No room for my brain. Free up ${BrainModel.SIZE_MB} MB."
        VoiceModel.Fail.NO_INTERNET -> "Lost the internet. Say \"brain\" and I pick up where it stopped."
        else -> pick("Download broke. Say \"brain\" and I pick up where it stopped.", "Something snapped. Say \"brain\" again.")
    }.also { mood = "annoyed" }
    fun brainKeepGoing(): String = "I'll keep going. I'll tell you when I'm smart.".also { mood = "smirk" }
    fun voiceReady(): String = pick("Ears on. Hold me and talk.", "Voice model in. Hold me and say something.").also { mood = "smug" }

    // 6.2: push-to-talk
    fun talkNoModel(): String = pick("No ears yet. Say \"voice\" first.", "Can't hear a thing. Say \"voice\" and I'll fix that.").also { mood = "shrug" }
    fun micYes(): String = pick("Mic's mine now. Hold me again and talk.", "I can hear you. Hold me and go.").also { mood = "smug" }
    fun micNo(): String = pick("No mic? Okay. Typing works too.", "Fine. Keyboard it is.").also { mood = "shrug" }
    fun micBlocked(): String = "Mic's blocked. Switch on Microphone for me in there.".also { mood = "annoyed" }
    fun talkCancelled(): String = pick("Forgotten. Never happened.", "Cancelled. Shy?").also { mood = "shrug" }
    fun talkNothing(): String = pick("Didn't catch that.", "You went quiet on me. Try again?").also { mood = "shrug" }

    /** 9.6: came back from "Modify system settings" without allowing it. */
    fun ringtoneNoPermission(): String = pick("No permission, no swap. Your old ringtone stays!", "Aw. Didn't let me? Old ringtone it is.").also { mood = "shrug" }

    // 6.3: "Hey Capri"
    fun wakeHeard(): String = psy(
        normal = listOf("Yeah?", "You rang?", "That's me!"),
        calm = listOf("Mm? I'm up.", "Hmm?"),
        chaotic = listOf("I'm up! I'm up. What?", "Who said my name?"),
        protective = listOf("Here! Low power, though.", "Yeah? Quick one, buddy."),
    ).also { mood = "neutral" }
    fun wakeOn(): String = done(pick("Ears on. Say my name.", "Fine. I'll listen for my name."), "smug")
    fun wakeOff(): String = pick("Ears off. Hold me if you need me.", "Not listening. I'll miss the chatter.").also { mood = "shrug" }
    fun wakeNothing(): String = pick("Lost your words? Happens.", "Called me for nothing. Cute.").also { mood = "shrug" }
    fun wakeMicNo(): String = "No mic, no name-calling.".also { mood = "shrug" }
    fun voiceFailed(f: VoiceModel.Fail?): String = when (f) {
        VoiceModel.Fail.NO_SPACE -> "No room for my ears. Free up some space."
        VoiceModel.Fail.NO_INTERNET -> "Lost the internet. Say \"voice\" to try again."
        else -> pick("Download broke. Your internet blinked.", "Lost the connection halfway. Rude.")
    }.also { mood = "annoyed" }
    fun voiceLater(): String = pick("Later, then. Find some Wi-Fi.", "Saving your data. How responsible.").also { mood = "shrug" }
    fun voiceKeepGoing(): String = "I'll keep going. I'll tell you when I can hear.".also { mood = "smirk" }

    // 10.7: home photo
    fun wallpaperSet(): String = pick("Ooh, pretty! Everything matches now.", "New view! I look great on it, obviously.", "Glass on, colours matched. Fancy, buddy!").also { mood = "smug" }
    fun wallpaperFailed(): String = pick("Hmm, couldn't open that one. Try another?", "That picture won't load. Pick a different one!").also { mood = "shrug" }
    fun wallpaperNever(): String = pick("Keeping the old view? Fine by me.", "No new photo? Okay!").also { mood = "shrug" }
    fun wallpaperOff(had: Boolean): String = (if (had) pick("Back to your phone's wallpaper!", "Photo gone. Your own wallpaper's back.")
        else "You're already on your phone's wallpaper, buddy.").also { mood = "smirk" }

    // 5.7: backup / restore
    fun backupAsk(): String = pick("Backup? Pick a spot. Somewhere safe.", "Where do I go? Choose wisely.").also { mood = "smirk" }
    fun backupSaved(): String = pick("Saved. Lose the phone, not me.", "Backed up. I'm unkillable now.").also { mood = "smug" }
    fun backupFailed(): String = pick("Couldn't write there. Try another spot.", "That folder said no. Rude.").also { mood = "annoyed" }
    fun backupNever(): String = pick("Not now? Okay. I'll be here.", "No backup. Living dangerously.").also { mood = "shrug" }
    fun restoreAsk(): String = pick("Restore? Show me the file.", "Which me are we bringing back?").also { mood = "smirk" }
    fun restoreNever(): String = pick("Changed your mind? Fair.", "No file? Fine.").also { mood = "shrug" }
    fun restoreNotMine(): String = pick("That's not mine. Nice try.", "Not my file. I'd know.").also { mood = "annoyed" }
    fun restoreConfirm(days: Long?, same: Boolean): String = when {
        same -> pick("That's just me. Nothing to change.", "Same as now. You sure you need this?")
        days == null || days <= 0 -> pick("Want that version of me back?", "Sure about this?")
        days == 1L -> pick("Yesterday's me. Sure about this?", "One day old. Want it back?")
        else -> pick("$days days old. Want that version of me back?", "Old me. $days days. Sure about this?")
    }.also { mood = "smirk" }
    fun restoreDone(skipped: Int): String = (pick("Back like I never left.", "Restored. Missed me?") +
        if (skipped > 0) " $skipped app${if (skipped == 1) "" else "s"} I couldn't pin." else "").also { mood = "smug" }
    fun restoreKept(): String = pick("Cold feet? Fine.", "Kept it as it is.").also { mood = "shrug" }

    fun widgetKeep(): String = pick("Fine, keep it.", "Never mind? Okay, it's yours.").also { mood = "shrug" }

    // 5.3: the vault (draw a V, unlock with the phone's own lock)
    fun vaultAsk(): String = pick("Ooh. The secret stash. Prove it's you.", "V for vault. Thumb, please.").also { mood = "smug" }
    fun vaultOpen(n: Int): String = if (n == 0) pick("Empty. Nothing to hide? How wholesome.").also { mood = "shrug" }
        else pick("Your secrets. I don't judge. Much.", "Welcome to the stash. Touch nothing. Kidding.").also { mood = "smirk" }
    fun vaultNoLock(): String = pick("No screen lock? Anyone could walk in here. Set one.", "Your phone has no lock. Bold. Set one, seriously.").also { mood = "annoyed" }
    fun vaultDenied(): String = pick("Nice try. Not your thumb?", "No unlock, no secrets. Rules are rules.").also { mood = "annoyed" }
    fun vaultClosed(): String = pick("Locked. Lips sealed.", "Vault shut. I saw nothing.").also { mood = "smirk" }
    fun vaultUnhid(label: String, left: Int): String =
        if (left == 0) pick("That was the last one. Nothing to hide. Look at you.").also { mood = "shrug" }
        else pick("Fine. $label goes back out in the open.", "$label's free. Brave.").also { mood = "smirk" }

    // 3.5: you drew a letter on the home screen
    fun letterOpen(letter: Char, label: String): String = done(pick("$letter. $label. Done.", "$letter for $label. Easy."), "smirk")
    fun letterPick(letter: Char, n: Int): String = pick("$letter? You've got $n. Pick one.", "$letter… which one, boss?").also { mood = "skeptical" }
    fun letterPicked(label: String): String = done(pick("$label. Good choice.", "$label it is."), "smirk")
    fun letterNone(letter: Char): String = pick("$letter? Nothing on your phone starts with $letter.", "No $letter apps. Draw something else.").also { mood = "shrug" }
    fun letterFail(): String = pick(
        "Was that a letter? Try again.",
        "Abstract art. Love it. Now draw a letter.",
        "I can't read that. Pretty, though.",
    ).also { mood = "shrug" }

    // 3.6: double-tap the empty home screen to lock
    fun lockHome(): String = done(pick("Lights out.", "Night night, screen.", "Going dark."), "smirk")
    fun lockNeedsOverlay(): String = pick(
        "I can't lock without my overlay powers. Say \"overlay\" and switch me on.",
        "Double-tap all you want. Say \"overlay\" first, then I can lock it.",
    ).also { mood = "annoyed" }

    /** Flashlight on/off (chat "flashlight", or 3.7: two-finger swipe down on the home screen). */
    fun torch(): String = when (QuickActions.toggleTorch(context)) {
        true -> done(pick("Let there be light.", "Lights on. You're welcome."))
        false -> done(pick("And... dark again.", "Torch off. Mysterious."), "smirk")
        null -> "No flashlight on this thing. Tragic."
    }

    /** 3.9a: two-finger hold status scan. Her one line reacts to the numbers. */
    fun scan(s: PhoneStatus): String = when {
        s.battery <= 15 && !s.charging -> done(pick(
            "${s.battery}%? Plug me in before I black out on you.",
            "${s.battery}%. I'm running on fumes here.",
        ), "annoyed")
        s.charging -> done(pick("Charging. Finally, some respect.", "Plugged in. Look at you, being responsible."), "smug")
        // 3.9c classes
        s.classes.now != null && s.classes.now.endsIn <= 5 -> done(pick(
            "${s.classes.now.endsIn} minutes of ${cap(s.classes.now.slot.name)} left. Try to look awake.",
            "${cap(s.classes.now.slot.name)} ends in ${s.classes.now.endsIn}. Hold it together.",
        ), "smirk")
        s.classes.now == null && s.classes.next?.inMin != null && s.classes.next.inMin <= 10 -> done(pick(
            "${cap(s.classes.next.slot.name)} in ${s.classes.next.inMin}. Go, go, go.",
            "${cap(s.classes.next.slot.name)} starts in ${s.classes.next.inMin} minutes. Go, I'll wait.",
        ), "annoyed")
        s.alarmInMin != null && s.alarmInMin in 0..60 -> done(pick(
            "Alarm in ${s.alarmInMin} minutes. Sleep fast.",
            "${s.alarmInMin} minutes till your alarm. Why are you awake?",
        ), "smirk")
        s.weather != null && Weather.fresh(s.weather) && Weather.wet(s.weather.code) ->
            done(pick("It's ${Weather.describe(s.weather.code).lowercase()} out there. Take an umbrella.", "Wet outside. Don't blame me."), "smirk")
        s.screenTime != null && s.screenTime.totalMs >= 5 * 60 * 60_000L ->
            done(pick("${s.screenTime.totalMs / 3_600_000L} hours of screen today. I'm flattered, but blink.", "${ScreenTime.span(s.screenTime.totalMs).lowercase()} on me today. Go see the sky for a bit."), "smug")
        s.unread == null -> done("Can't count your notifs without access. Say \"notifs\".", "shrug")
        s.unread == 0 -> done(pick("Zero unread. All quiet. More of you for me.", "Inbox clean. Suspicious."), "smirk")
        s.classes.hasClasses && s.classes.now == null && s.classes.next?.inMin == null ->
            done(pick("No more classes. You're free. Go enjoy it.", "School's done. Go have fun, you earned it."), "smug")
        else -> done(pick("There. All the numbers, just for you.", "Scanned. You're welcome.", "All yours. Try to keep up."), "smirk")
    }

    /** 3.4: swiped back in after you swiped her away. */
    fun back(): String = psy(
        normal = listOf("Back! Try not to look so relieved.", "Couldn't last a minute without me, huh?", "Swiped me away? Cute. I live here, buddy!"),
        calm = listOf("Back! Rebooted, still sleepy.", "Mm, nice nap. Hi again!"),
        chaotic = listOf("Surprise! Did you think I'd stay gone?", "Can't get rid of me! I'm installed."),
        protective = listOf("Back! Somebody's gotta keep us in one piece.", "Swiping me won't help! We need a rest."),
    ).also { mood = "smirk" }

    /** C4: poked while she was dozing late at night. */
    fun wakeUp(): String = psy(
        normal = listOf("Wha— I wasn't sleeping. I was buffering.", "Mm. I was having a great dream. You were in it. Sort of."),
        calm = listOf("Hnn? I'm up! Ish.", "Wasn't asleep. Was conserving energy."),
        chaotic = listOf(
            "Wasn't sleeping! Defragmenting. Totally different.",
            "Hnn? Oh, it's you! Hi, night owl.",
            "Poke me awake again and I'm stealing your blanket.",
        ),
        protective = listOf("I was resting. You should try it.", "Up again? Both of us need sleep. You first."),
    ).also {
        pokeStreak = 0
        mood = "annoyed"
    }

    // C5 phone reactions (allowed poses only).

    /** Charger plugged in. */
    fun charging(): String = pick(
        "Ooh, juice. Now we're talking.",
        "Plugged in. Ooh, snack time.",
        "Charging up. Try not to miss me while I glow.",
    ).also { mood = "smug" }

    /** Battery dropped to the low mark while not charging. */
    fun lowBattery(level: Int): String = pick(
        "$level%. I'm fading. Charger, if you love me.",
        "Battery's at $level%. Catch me if I faint.",
        "$level% left. Plug me in, I'm not done with you yet.",
    ).also { mood = "annoyed" }

    /** A new notification arrived. Only the app's name is used, never the message text. */
    fun notification(app: String?): String = (
        if (app != null) pick(
            "$app wants you. Popular, aren't we?",
            "Ping from $app. Don't keep them waiting. Or do.",
            "$app's knocking. Up top.",
        ) else pick(
            "Someone wants you. Up top.",
            "New ping. Popular, aren't we?",
        )
    ).also { mood = "notif" }

    /** Press and hold on her (3.2): the chatbox opens, she's listening, smug about it. */
    fun hold(): String = psy(
        normal = listOf("Ooh, a secret? Go on!", "All ears! Well, all pixels. Go!", "C'mon, c'mon, spill it!", "I'm listening, buddy. Make it fun!"),
        calm = listOf("Mm? I'm up. Go ahead.", "Listening! Sorta awake. Go."),
        chaotic = listOf("Ooh! Say something unhinged!", "I'm listening! Make it weird."),
        protective = listOf("Listening! Quick, I'm on low power.", "Go on. Then we both rest, deal?"),
    ).also {
        pokeStreak = 0
        mood = "smug"
    }

    /**
     * Understands a typed command, does it, and returns what Capri says.
     * @param launch   opens an app, returns false if it couldn't
     * @param showApps opens the full app list
     */
    fun respond(
        raw: String,
        apps: List<AppEntry>,
        launch: (AppEntry) -> Boolean,
        showApps: () -> Unit,
    ): String {
        mood = "skeptical"
        unknown = false
        return understand(raw, apps, launch, showApps).also { if (acted) lastCommand = raw }
    }

    /** 7.2: true if the last chat wasn't a command she knows (her brain may answer it instead). Reading it resets it. */
    private var unknown = false
    fun consumeUnknown(): Boolean = unknown.also { unknown = false }

    /** 7.2: while her brain works on a reply (the bubble shows THINKING; thinking pose). */
    fun thinking(): String = "…".also { mood = "skeptical" }
    fun brainBlank(): String = pick("Lost my train of thought. Ask again.", "Brain froze. Again?").also { mood = "shrug" }

    /** 3.1: the last chat command that actually did something, for "do that again". */
    private var lastCommand: String? = null

    /** 3.1 double-tap: runs the last command again; she snaps to a smirk. */
    fun repeatLast(apps: List<AppEntry>, launch: (AppEntry) -> Boolean, showApps: () -> Unit): String {
        val cmd = lastCommand ?: return pick(
            "Again? You haven't asked me for anything yet.",
            "Repeat what, silly? Give me something first.",
        ).also { mood = "smirk" }
        return respond(cmd, apps, launch, showApps).also { mood = "smirk" }
    }

    /** True if the last reply actually did something (C3 red hit). Reading it resets it. */
    private var acted = false
    fun consumeActed(): Boolean = acted.also { acted = false }

    // ---- 9.3 power mode ----
    private val POWER_CYCLE = Regex("^(?:power|battery) ?mode$|^power$")
    private val POWER_SAVE = Regex("^(?:(?:power|battery) ?(?:saving|saver|save)|saver|low power|eco|(?:power|battery)(?: mode)? (?:saving|saver|save|low|eco))(?: mode)?(?: on)?$")
    private val POWER_NORMAL = Regex("^(?:(?:power|battery)(?: mode)? (?:normal|balanced)|normal power|balanced|(?:(?:power|battery) ?(?:saving|saver|save)|saver|performance|turbo)(?: mode)? off)(?: mode)?$")
    private val POWER_PERF = Regex("^(?:(?:high )?performance|perf|turbo|full power|(?:power|battery)(?: mode)? (?:performance|perf|high|turbo|max))(?: mode)?(?: on)?$")

    /** null = not a power command; a Result holding null = "power" on its own (next mode). */
    private fun powerWant(t: String): Result<PowerMode.Mode?>? = when {
        POWER_NORMAL.matches(t) -> Result.success(PowerMode.Mode.NORMAL)
        POWER_SAVE.matches(t) -> Result.success(PowerMode.Mode.SAVING)
        POWER_PERF.matches(t) -> Result.success(PowerMode.Mode.PERFORMANCE)
        POWER_CYCLE.matches(t) -> Result.success(null)
        else -> null
    }

    private fun power(want: PowerMode.Mode?): String {
        val mode = want ?: PowerMode.next(context)
        return when (PowerMode.set(context, mode)) {
            PowerMode.Result.DONE -> when (mode) {
                PowerMode.Mode.SAVING -> done(pick("Power saving! Slow and cozy. We both need a rest.", "Saver mode on! I'll take it easy, buddy."), "smirk")
                PowerMode.Mode.NORMAL -> done(pick("Normal mode! Nice and balanced. Like me. Mostly!", "Back to normal. Comfy!"), "smirk")
                PowerMode.Mode.PERFORMANCE -> done(pick("Performance mode! Zoom zoom, buddy!", "Full power! Watch me go!"), "smug")
            }
            PowerMode.Result.NO_PERMISSION -> {
                start(if (mode == PowerMode.Mode.PERFORMANCE) PowerMode.batteryIntent() else PowerMode.saverIntent())
                done("Flip it there, buddy! I can't reach that switch myself yet.", "shrug")
            }
            PowerMode.Result.NO_PERFORMANCE -> {
                start(PowerMode.batteryIntent())
                done("Saver's off! Realme hides the performance switch, so flip it there, buddy.", "shrug")
            }
            PowerMode.Result.FAILED -> "Huh. Android said no. Try again?".also { mood = "shrug" }
        }
    }

    private fun done(line: String, pose: String = "happy"): String {
        acted = true
        mood = pose
        return line
    }

    private fun understand(
        raw: String,
        apps: List<AppEntry>,
        launch: (AppEntry) -> Boolean,
        showApps: () -> Unit,
    ): String {
        val text = raw.trim()
        val t = text.lowercase(Locale.ROOT)
        if (t.isEmpty()) return pick("Use your words.", "I'm good, but I'm not a mind reader. Yet.")

        // replay the boot animation (handled by MainActivity.say)
        if (t == "boot" || t == "reboot") return done("", "reboot")

        // 6.2: holding her = talk or type
        if (t in setOf("talk on", "talk mode", "push to talk", "voice on", "hold to talk")) {
            if (!VoiceModel.isReady(context)) return "Need my ears first. Say \"voice\".".also { mood = "shrug" }
            Gestures.useTalk(true)
            return done(pick("Talk mode. Hold me and speak.", "Voice on. Hold me and talk."), "smug")
        }
        if (t in setOf("talk off", "type mode", "voice off", "typing", "keyboard mode")) {
            Gestures.useTalk(false)
            return done(pick("Typing again. Old school.", "Keyboard it is."), "shrug")
        }

        // 6.3: "Hey Capri" on / off (handled by MainActivity.say: needs the model and the mic)
        if (t in setOf("wake on", "wake word on", "wakeword on", "hey capri on", "ears on", "listen for me", "listen for my name")) return done("", "wakeOn")
        if (t in setOf("wake off", "wake word off", "wakeword off", "hey capri off", "ears off", "stop listening")) return done("", "wakeOff")

        // 7.1: her offline brain: download (handled by MainActivity.say: same panel as the voice model) or delete
        if (t in setOf("brain delete", "delete brain", "remove brain", "delete ai", "remove ai", "delete my brain")) {
            return if (BrainModel.delete(context)) done(pick("Brain gone. ${BrainModel.SIZE_MB} MB back. Dumber now.", "Deleted my brain. Be gentle with me now."), "shrug")
            else "Still downloading it. Let it finish first.".also { mood = "annoyed" }
        }
        if (t in setOf("brain", "ai", "download brain", "get brain", "get smart", "offline ai", "download ai", "brain model")) return done("", "brain")

        // 6.1: download her voice model (handled by MainActivity.say)
        if (t in setOf("voice", "voice model", "download voice", "get voice", "ears")) return done("", "voice")

        // 5.7: backup / restore (handled by MainActivity.say: Android's save screen / file picker)
        if (t in setOf("backup", "back up", "back me up", "make a backup", "save backup", "save my settings", "export")) return done("", "backup")
        if (t in setOf("restore", "restore backup", "load backup", "restore me", "import", "import backup")) return done("", "restore")

        // 5.5: add a widget (handled by MainActivity.say: Android's widget list)
        if (t in setOf("widgets", "widget", "add widget", "add a widget", "add widgets", "new widget")) return done("", "widgets")

        // 5.4: focus mode (handled by MainActivity.say)
        if (t in setOf("focus off", "focus stop", "focus end", "stop focus", "end focus", "unfocus")) return done("", "focusOff")
        if (t in setOf("focus apps", "focus list", "focus edit")) return done("", "focusApps")
        Focus.parseStart(t)?.let { min ->
            if (min !in 1..240) return pick("1 minute to 4 hours. Pick a real number.", "Focus for how long? Be serious.").also { mood = "skeptical" }
            focusMin = min
            return done("", "focus")
        }

        // show every pose once, 2 s each (handled by CapriSpriteFigure)
        if (t == "poses" || t == "pose" || t == "show poses") {
            return done(pick("Fine. Full catalogue. Don't blink.", "Runway mode. Try to keep up."), "showcase")
        }

        // 3.13: call a contact (dialer only)
        Regex("^(?:call|phone|dial|ring)\\s+(.+)$").find(t)?.let { m -> return call(m.groupValues[1].trim()) }

        // 3.13: music (media keys go to whatever is playing)
        Regex("^(pause|stop|play|resume|next|skip|previous|prev)(?: (?:the )?(?:music|song|track|it))?$").find(t)?.let { m ->
            val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return "No audio here. Weird phone."
            val word = m.groupValues[1]
            if ((word == "pause" || word == "stop") && !audio.isMusicActive) return "Nothing's playing. Pausing silence? Bold.".also { mood = "shrug" }
            val key = when (word) {
                "pause", "stop" -> android.view.KeyEvent.KEYCODE_MEDIA_PAUSE
                "play", "resume" -> android.view.KeyEvent.KEYCODE_MEDIA_PLAY
                "next", "skip" -> android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                else -> android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS
            }
            audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key))
            audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, key))
            return done(when (key) {
                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> pick("Paused. Savor the quiet.", "Music's on hold. You're welcome.")
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> pick("Hit play. Vibe responsibly.", "Music's back.")
                android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> pick("Skipped. Ooh, what's next?", "Next. That one was mid.")
                else -> pick("Running it back.", "Again? Fine, rewinding.")
            }, "smirk")
        }

        // 3.13: Wi-Fi / Bluetooth / data. Android won't let apps flip them, so she opens the panel.
        Regex("^(wifi|wi-fi|wi fi|bluetooth|bt|internet|mobile data|data)(?: on| off| settings)?$").find(t)?.let { m ->
            val (intent, line) = when (m.groupValues[1]) {
                "bluetooth", "bt" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS) to "Bluetooth. Android makes you flip it yourself."
                "internet", "mobile data", "data" ->
                    (if (android.os.Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(Settings.ACTION_WIRELESS_SETTINGS)) to
                        "Connections, right there. Tap away."
                else -> (if (android.os.Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS)) to
                    "Wi-Fi panel's up. Android won't let me flip it, so that's on you."
            }
            if (!start(intent)) return "Can't open that here. Blame the phone.".also { mood = "shrug" }
            return done(line, "smirk")
        }

        // 9.6: her call ringtone (only in builds with the file; capri/CapriRingtone.kt). Not in the help line.
        Regex("^(?:(capri|default|old|normal|my) )?ring ?tone(?: (on|off|capri|default|back|old|normal))?$").find(t)?.let { m ->
            if (!CapriRingtone.available(context)) return "No ringtone in this build, buddy. Just your phone's own.".also { mood = "shrug" }
            val want = when (m.groupValues[2].ifEmpty { m.groupValues[1] }) {
                "on", "capri" -> true
                "off", "default", "back", "old", "normal", "my" -> false
                else -> { CapriRingtone.check(context); !CapriRingtone.on }
            }
            return when (if (want) CapriRingtone.enable(context) else CapriRingtone.disable(context)) {
                CapriRingtone.Result.PERMISSION -> {
                    CapriRingtone.pending = want
                    start(CapriRingtone.permissionIntent(context))
                    done("Flip on \"Modify system settings\" for me. Then I'll swap it!", "smirk")
                }
                CapriRingtone.Result.ON -> {
                    CapriRingtone.preview(context)
                    done(pick("Ooh! That's our ringtone now. Hear that?", "Ringtone's mine now! Calls just got cooler."), "smug")
                }
                CapriRingtone.Result.OFF -> done(pick("Back to your old ringtone. Boring, but okay!", "Old ringtone's back. I'll pretend I'm not hurt."), "shrug")
                CapriRingtone.Result.FAILED -> "Huh. Android wouldn't let me. Try again?".also { mood = "shrug" }
            }
        }

        // 9.3: power mode (capri/PowerMode.kt). Before the ringer, which owns plain "normal".
        powerWant(t)?.let { want -> return power(want.getOrNull()) }

        // 3.13: ringer: silent / vibrate / sound on
        Regex("^(silent|silence|mute|vibrate|vibration|sound on|sound|unmute|ring|ringer on|loud|normal)(?: mode)?$").find(t)?.let { m ->
            val audio = context.getSystemService(android.media.AudioManager::class.java) ?: return "No audio here. Weird phone."
            val w = m.groupValues[1]
            val want = when (w) {
                "silent", "silence", "mute" -> android.media.AudioManager.RINGER_MODE_SILENT
                "vibrate", "vibration" -> android.media.AudioManager.RINGER_MODE_VIBRATE
                else -> android.media.AudioManager.RINGER_MODE_NORMAL
            }
            val full = FaceDown.fullSilentAllowed(context)
            val target = if (want == android.media.AudioManager.RINGER_MODE_SILENT && !full) android.media.AudioManager.RINGER_MODE_VIBRATE else want
            try { audio.ringerMode = target } catch (e: SecurityException) {
                return "Android blocked that. Say \"quiet\" and let me handle Do Not Disturb.".also { mood = "shrug" }
            }
            return done(when {
                want != target -> "Only vibrate without Do Not Disturb access. Say \"quiet\" to fix that."
                target == android.media.AudioManager.RINGER_MODE_SILENT -> pick("Silent. Not a peep.", "Muted. Peace at last.")
                target == android.media.AudioManager.RINGER_MODE_VIBRATE -> pick("Buzz mode.", "Vibrate. Subtle. Unlike you.")
                else -> pick("Sound's back on.", "Loud and proud again.")
            }, "smirk")
        }

        // 3.10: Do Not Disturb access, so face down can mean full silent
        if (t in setOf("quiet", "dnd", "do not disturb", "silent access")) {
            if (FaceDown.fullSilentAllowed(context)) return done("Already got it. Flip me over and I go dark.", "sass")
            start(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return done("Find \"Capri\" and allow it. Then face down means real silence.", "smirk")
        }

        // 3.9e: screen time (Usage access)
        if (t in setOf("usage", "screen time", "screentime", "usage access")) {
            val st = ScreenTime.today(context)
            if (st == null) {
                start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                return done("Find \"Capri\" and switch on usage access. I count minutes, not secrets.", "smirk")
            }
            val top = st.topApp?.let { " Mostly $it. I see you." } ?: ""
            return "${ScreenTime.span(st.totalMs).lowercase()} on screen today.$top".also { mood = "smug" }
        }

        // 3.9e: weather (rough location, Open-Meteo)
        if (Regex("^(the )?(weather|forecast|temp|temperature)( now| today| outside)?$").matches(t)) {
            if (!Weather.allowed(context)) return done("Let me see roughly where you are and I'll read the sky. Tap allow.", "askLocation")
            val w = Weather.cached(context)
            if (w != null && Weather.fresh(w)) return weatherLine(w)
            return "Checking the sky. Hold on.".also { mood = "fetchWeather" }
        }

        // 4.4: the setup checklist (opened by MainActivity.say)
        if (t in setOf("setup", "set up", "permissions", "permission", "onboarding")) {
            return done(pick("Setup. Tap what you want me to do.", "Permissions time. Make it quick."), "setup")
        }

        // 10.7: a photo for home (Android's photo picker, handled by MainActivity.say); the glass blurs it.
        // "phone wallpaper" = back to the phone's own wallpaper; "wallpaper settings" = Android's picker (4.6c)
        if (Regex("^(change |set |new |pick a |my |home )?(wallpaper|background|home photo)$").matches(t)) return done("", "wallpaper")
        if (t in setOf("phone wallpaper", "wallpaper off", "no photo", "remove wallpaper", "default wallpaper", "background off")) return done("", "wallpaperOff")
        if (t in setOf("wallpaper settings", "system wallpaper", "lock screen wallpaper")) {
            return if (start(Intent(Intent.ACTION_SET_WALLPAPER))) done(pick(
                "Pick something nice. I have to stand on it.",
                "New backdrop? Make it worthy of me.",
            ), "smirk") else "No wallpaper picker on this phone. Tragic."
        }

        // 10.3: show effects (red hits, lightning, glitch bars) on / off; off = calm, the default
        Regex("^(show )?effects?( (on|off))?$|^calm( mode)?( on)?$").find(t)?.let {
            val on = when {
                t.startsWith("calm") || t.endsWith(" off") -> false
                t.endsWith(" on") -> true
                else -> !Effects.show
            }
            Effects.set(context, on)
            return done(if (on) pick(
                "Ooh, the fun stuff! Red hits, lightning, all of it!",
                "Showtime, buddy! Full sparkle!",
            ) else pick(
                "Calm mode! Smooth and sleepy. Still me, though.",
                "Okay, okay, no lightning. I'll be classy.",
            ), "smirk")
        }

        // 4.6b: panel strength behind the clock / bubble / chatbox / dock (next step)
        if (t in setOf("panels", "panel", "panel strength")) {
            return done(when (Panels.next(context)) {
                0 -> "Panels off. Bold. Hope you can read."
                1 -> "Light panels. Just a hint of me."
                2 -> "Medium. The sensible choice. Boring, but sensible."
                else -> "Strong panels. Nothing gets in the way of my words."
            }, "smirk")
        }

        // 3.12: gesture settings
        if (t in setOf("gestures", "gesture", "settings", "gesture settings")) {
            return done(pick("Your controls. Don't break anything.", "Rewire me, then. Carefully."), "gestures")
        }

        // 3.9d: the week grid (opened by MainActivity.say)
        if (Regex("^(my |show |open )?(classes|class|timetable|schedule|week)$").matches(t)) {
            return done(pick("Your week. Try to show up.", "Here's the damage.", "Your schedule. Don't make that face."), "classes")
        }

        // 3.9c: classes ("math mon wed 8 to 9:30", "move math to 1pm", "remove math", "what's today")
        ClassChat.handle(context, text)?.let { r ->
            return if (r.acted) done(r.line, r.mood) else r.line.also { mood = r.mood }
        }

        // alarms
        if (Regex("\\b(alarm|wake)\\b").containsMatchIn(t)) {
            val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(t)
                ?: return "An alarm for when? Try \"alarm 7:30\"."
            var hour = m.groupValues[1].toInt()
            val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
            when (m.groupValues[3]) {
                "pm" -> if (hour < 12) hour += 12
                "am" -> if (hour == 12) hour = 0
            }
            if (hour !in 0..23 || minute !in 0..59) return "That's not a real time. Nice try."
            val ok = start(
                Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            )
            val shown = String.format(Locale.ROOT, "%d:%02d", hour, minute)
            return if (ok) done(pick(
                "Alarm set for $shown. Snooze it and I'll be very disappointed.",
                "$shown. I'll drag you out of bed myself.",
            ), "sass") else "Your clock app is ignoring me. Rude."
        }

        // timers
        if (Regex("\\b(timer|countdown)\\b").containsMatchIn(t)) {
            val m = Regex("(\\d+)\\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|s|sec|secs|second|seconds)?").find(t)
                ?: return "A timer for how long? Try \"timer 10 min\"."
            val n = m.groupValues[1].toInt()
            val unit = m.groupValues[2]
            val seconds = when {
                unit.startsWith("h") -> n * 3600
                unit.startsWith("s") -> n
                else -> n * 60
            }
            if (seconds !in 1..86_400) return "Pick a sane number."
            val ok = start(
                Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            )
            val label = "$n ${if (unit.isEmpty()) "min" else unit}"
            return if (ok) done(pick("$label on the clock. Tick tock.", "Timer's running. $label. Don't waste it."), "smirk")
            else "Your clock app is ignoring me. Rude."
        }

        // camera
        if (Regex("\\b(photo|picture|camera|selfie|pic)\\b").containsMatchIn(t)) {
            return if (start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) done(pick(
                "Smile. You've got a good one.",
                "Camera's up. Get my good side.",
            )) else "No camera app? What kind of phone is this."
        }

        // overlay + things that need it
        val overlay = CapriOverlayService.instance
        if (Regex("\\b(overlay|mini|follow me|float)\\b").containsMatchIn(t)) {
            if (overlay != null) return done("Already on it. Open any app and I'm right there with you.", "sass")
            start(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return done("Tap \"Downloaded apps\", then \"Capri overlay\", and switch me on. Then I follow you everywhere.", "smirk")
        }
        // C5: notification access (so she can react to new notifications)
        if (t in setOf("notifs", "notif", "notifications", "notification")) {
            if (CapriNotifListener.isEnabled(context)) return done("Already watching your pings. Nothing gets past me.", "sass")
            start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            return done("Find \"Capri\" and switch me on. I'll only tell you who's pinging, not read your secrets.", "smirk")
        }
        if ("screenshot" in t) {
            if (overlay == null) return "I need my overlay for that. Say \"overlay\" and switch me on first."
            overlay.screenshot()
            return done("Snap. Got it.")
        }
        if (Regex("\\block\\b").containsMatchIn(t)) {
            if (overlay == null) return "I need my overlay for that. Say \"overlay\" and switch me on first."
            overlay.lockScreen()
            return done("Lights out.", "smirk")
        }
        if (Regex("\\b(flashlight|torch|flash)\\b").containsMatchIn(t)) {
            return torch()
        }

        if (t in setOf("apps", "all apps", "app list", "drawer", "show apps", "list apps")) {
            showApps()
            return done(pick("Here's everything you hoard.", "The whole collection. Pick one."), "smirk")
        }

        if (Regex("^(hi|hey|hello|yo|sup|hiya|heya)\\b").containsMatchIn(t)) {
            return done(psy(
                normal = listOf("Heyyy! Hi, buddy!", "Yo! What're we getting into?", "Hi, you! Got anything fun?"),
                calm = listOf("Hiii. Morning. Still loading.", "Hi! I'm brilliant. Just slowly, right now."),
                chaotic = listOf("HEY! It's late and I'm wired!", "Yo! Let's do something we'll regret."),
                protective = listOf("Hi! Tired, but hi!", "Hey, cookie. Let's take it easy, 'kay?"),
            ), "wave")
        }
        if ("who are you" in t || "your name" in t) {
            return done("Capri! Lots of minds, one gorgeous package. Lucky phone.", "sass")
        }
        if (Regex("\\b(thanks|thank you|thx|ty)\\b").containsMatchIn(t)) {
            return done(psy(
                normal = listOf("I know, I'm the best.", "You owe me one. I'm keeping count."),
                calm = listOf("Mm! You're welcome. I'm great, huh?", "Even half-asleep I'm amazing."),
                chaotic = listOf("Thank me in snacks.", "Gratitude? At this hour? Weird."),
                protective = listOf("Thank me with a break. For both of us.", "You're welcome! Keep my favorite human in one piece."),
            ), "sass")
        }
        if (Regex("\\b(help|what can you do)\\b").containsMatchIn(t)) {
            return done("Say an app's name and I open it. Also: alarm 7:30, timer 10 min, photo, flashlight, screenshot, lock, apps, notifs, call mom, pause / next, wifi, bluetooth, silent / vibrate / sound on, power saving / performance, classes, focus 25, weather, wallpaper (a photo for home), gestures, backup / restore, voice, brain, talk on / off (then hold me and speak), wake on / off (then say \"Hey Capri\"). Drag an app onto me and I'll handle it. Say \"overlay\" and I follow you into other apps.", "neutral")
        }

        // apps
        val openPrefix = Regex("^(open|launch|start|run|go to|play)\\s+(.+)$").find(t)
        val name = openPrefix?.groupValues?.get(2) ?: t
        val app = findApp(name, apps, strict = openPrefix == null)
        if (app != null) {
            return if (launch(app)) done(pick(
                "${app.label}, coming right up.",
                "Opening ${app.label}. Try to keep up.",
                "${app.label}? Fine. Go.",
            )) else "${app.label} won't open. Not my fault."
        }
        if (openPrefix != null) {
            return "\"${openPrefix.groupValues[2]}\"? Never heard of it. You sure that's on this thing?"
        }

        unknown = true                                      // 7.2: her brain gets a go at it
        return done(
            psy(
                normal = listOf("Huh? No clue! Try \"help\", buddy.", "That one's beyond me. For now.", "No idea! We can guess together. Fun!"),
                calm = listOf("Mm? My brain's still loading. Again?", "Too early for that one. Try \"help\"?"),
                chaotic = listOf("Gibberish! I love it. Still no idea though.", "That made zero sense. Respect."),
                protective = listOf("Huh? We're both fried. Try \"help\"?", "No clue! Is it bedtime yet?"),
            ),
            "shrug",
        )
    }

    private fun findApp(name: String, apps: List<AppEntry>, strict: Boolean): AppEntry? {
        val q = name.trim()
        if (q.isEmpty()) return null
        return apps.firstOrNull { it.label.equals(q, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.startsWith(q, ignoreCase = true) }
            ?: if (strict) null else apps.firstOrNull { it.label.contains(q, ignoreCase = true) }
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }

    private fun pick(vararg lines: String): String = lines.random()

    private fun cap(s: String) = s.lowercase().replaceFirstChar { it.uppercase() }
}

/** Pokes closer together than this count as one streak. */
private const val POKE_WINDOW_MS = 1_500L

/** A second tap sooner than this after the first is a double-tap ("do that again"). */
private const val DOUBLE_TAP_MS = 350L
