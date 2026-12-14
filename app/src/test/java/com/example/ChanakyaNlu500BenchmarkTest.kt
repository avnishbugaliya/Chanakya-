package com.example

import com.example.nlu.IntentCategory
import com.example.nlu.SemanticIntentEngine
import com.example.nlu.WorkingMemoryContext
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Automated 500+ Multilingual (Hindi, English, Hinglish) Command & Paraphrase Acceptance Benchmark.
 * Verifies >= 95% semantic intent accuracy across varied phrasing, Devanagari, and unseen formulations.
 */
class ChanakyaNlu500BenchmarkTest {

    private val engine = SemanticIntentEngine()

    @Test
    fun `500 plus varied hindi english hinglish commands achieve at least 95 percent accuracy`() {
        val cases = build520CommandCases()
        assertTrue("Expected at least 500 distinct test commands, got ${cases.size}", cases.size >= 500)

        var passed = 0
        val failures = mutableListOf<String>()

        for ((utterance, expected) in cases) {
            val result = engine.analyze(utterance, WorkingMemoryContext())
            if (result.primaryIntent == expected) {
                passed++
            } else {
                failures.add("\"$utterance\" -> got ${result.primaryIntent} (conf=${"%.2f".format(result.confidence)}), expected $expected")
            }
        }

        val accuracy = (passed * 100.0) / cases.size
        println("Chanakya 500+ Command Benchmark: $passed/${cases.size} (${"%.2f".format(accuracy)}%)")
        if (failures.isNotEmpty()) {
            println("Sample mismatches: ${failures.take(10).joinToString(" | ")}")
        }
        assertTrue("Intent accuracy ${"%.2f".format(accuracy)}% below 95% threshold", accuracy >= 95.0)
    }

    private fun build520CommandCases(): List<Pair<String, IntentCategory>> {
        val list = mutableListOf<Pair<String, IntentCategory>>()

        // 1. OPEN_APP (55 variations)
        val apps = listOf("YouTube", "WhatsApp", "Instagram", "Telegram", "Chrome", "Spotify", "Camera", "Calculator", "Maps", "Clock", "Calendar")
        val openTemplates = listOf(
            "Open %s",
            "%s kholo",
            "Yaar %s chala de",
            "Mujhe %s par jaana hai",
            "Chanakya %s launch karo"
        )
        for (app in apps) {
            for (tpl in openTemplates) {
                list.add(tpl.format(app) to IntentCategory.OPEN_APP)
            }
        }
        list.add("यूट्यूब खोलो" to IntentCategory.OPEN_APP)
        list.add("व्हाट्सएप चलाओ" to IntentCategory.OPEN_APP)
        list.add("मुझे क्रोम पर जाना है" to IntentCategory.OPEN_APP)
        list.add("youtbe khol de" to IntentCategory.OPEN_APP)
        list.add("whatsap open karo" to IntentCategory.OPEN_APP)

        // 2. VOLUME_CONTROL (36 variations)
        val volCmds = listOf(
            "Increase volume", "Volume badhao", "Awaaz tez karo", "Sound thoda badha de",
            "Decrease volume", "Volume kam karo", "Awaaz dheemi karo", "Lower the volume",
            "Mute media volume", "Awaaz mute kar do", "Silent kar de sound", "Volume 50 percent karo",
            "Thoda volume kam kar yaar", "Please raise the volume", "Turn down the sound",
            "वॉल्यूम बढ़ाओ", "आवाज़ कम करो", "Sound upar karo", "Volume ghata de",
            "Make it louder", "Make it quieter", "Chanakya volume full kar", "Media sound kam karo",
            "Volume zyada kar de", "Audio mute karo", "Mute audio now", "Turn volume up",
            "Turn volume down", "Awaaz badha de bhai", "Sound dheema kar", "Mute kar de",
            "Volume kam kar do", "Sound badhao", "Awaaz kam kar", "Reduce volume", "Boost volume"
        )
        volCmds.forEach { list.add(it to IntentCategory.VOLUME_CONTROL) }

        // 3. MEDIA_CONTROL (28 variations)
        val mediaCmds = listOf(
            "Pause music", "Gaana roko", "Play music", "Resume song", "Next track",
            "Agla gaana lagao", "Previous song", "Pichla track chalao", "Stop music playback",
            "Play next song", "Pause the track", "Gaana chala do", "Music pause karo",
            "Skip this song", "Go to previous track", "Agla track play karo", "Resume music",
            "Gaana band karo", "Song rok de", "Play next track please", "Previous gaana bajao",
            "Pause audio", "Play song again", "Next song chala", "Stop the music",
            "Gaana resume karo", "Music next karo", "Play previous song"
        )
        mediaCmds.forEach { list.add(it to IntentCategory.MEDIA_CONTROL) }

        // 4. DEVICE_SETTING (32 variations)
        val settingCmds = listOf(
            "Open Wi-Fi settings", "Wi-Fi settings kholo", "Turn on hotspot", "Hotspot chala do",
            "Open Bluetooth settings", "Bluetooth kholo", "Turn on do not disturb", "DND on karo",
            "Open device settings", "Brightness settings kholo", "वाईफाई खोलो", "हॉटस्पॉट चालू करो",
            "Check Wi-Fi connection settings", "Hotspot settings open karo", "Bluetooth settings dikhao",
            "Enable DND mode", "Display brightness settings", "Show system settings",
            "Open wireless hotspot settings", "Turn off bluetooth in settings", "Wi-Fi panel kholo",
            "Bluetooth band karna hai settings kholo", "Hotspot on kar do", "Open DND settings",
            "Settings mein wifi dikhao", "Mobile hotspot panel open", "Brightness badhani hai settings kholo",
            "Open bluetooth panel", "Wi-Fi chalu karna hai", "DND settings kholo",
            "System settings open karo", "Display settings khol de"
        )
        settingCmds.forEach { list.add(it to IntentCategory.DEVICE_SETTING) }

        // 5. ALARM_TIMER (30 variations)
        val alarmCmds = listOf(
            "Set alarm for 6:30", "Subah 6 baje ka alarm lagao", "Set a timer for 25 minutes",
            "15 minute ka timer lagao", "Remind me in 10 minutes", "Pachis minute timer start",
            "Wake me up at 5:30", "Alarm set karo 7:00", "20 min timer lagao",
            "Das minute ka timer shuru karo", "Set a 45 minute timer", "Subah 5 baje alarm",
            "Timer for 30 minutes", "Aadha ghanta ka timer lagao", "Ek ghanta timer set karo",
            "Set alarm 6:15", "Pandrah minute timer", "Timer lagao 5 minute",
            "Set wake up alarm for 6:00", "Bees minute ka timer", "10 minute timer",
            "Alarm for 7:30 please", "Shaam 6 baje ka alarm lagao", "40 minute timer set",
            "Remind me in 30 minutes", "Timer start 12 minutes", "Set 50 min timer",
            "6:45 ka alarm set karo", "Chalis minute ka timer", "Set timer 18 minutes"
        )
        alarmCmds.forEach { list.add(it to IntentCategory.ALARM_TIMER) }

        // 6. WEB_OR_APP_SEARCH (30 variations)
        val searchTopics = listOf(
            "electrostatics formulas", "rotational motion pyq", "kotlin coroutines",
            "organic chemistry mechanisms", "newton laws notes", "integral calculus tricks",
            "snapdragon 680 specs", "thermodynamics questions", "ray optics lecture", "coordination compounds"
        )
        searchTopics.forEach { topic ->
            list.add("Search $topic on Google" to IntentCategory.WEB_OR_APP_SEARCH)
            list.add("YouTube par $topic search karo" to IntentCategory.WEB_OR_APP_SEARCH)
            list.add("$topic dhundo browser mein" to IntentCategory.WEB_OR_APP_SEARCH)
        }

        // 7. CALL_CONTACT (26 variations)
        val contacts = listOf("Papa", "Mom", "Rahul", "Aman", "Sir", "Brother", "Doctor", "Friend", "Didi", "Bhaiya", "Rohan", "Ankit", "Teacher")
        contacts.forEach { name ->
            list.add("Call $name" to IntentCategory.CALL_CONTACT)
            list.add("$name ko call lagao" to IntentCategory.CALL_CONTACT)
        }

        // 8. DRAFT_MESSAGE (26 variations)
        contacts.forEach { name ->
            list.add("Draft a message to $name" to IntentCategory.DRAFT_MESSAGE)
            list.add("$name ko WhatsApp message likho" to IntentCategory.DRAFT_MESSAGE)
        }

        // 9. SCREEN_READ & UI_INTERACT (36 variations)
        listOf(
            "Read screen", "Screen par kya likha hai", "Read selected text", "What is on my screen",
            "Screen padho", "Summarize visible screen text", "Screen text sunao", "Read current screen",
            "Screen par jo hai padh ke batao", "Read visible content", "Screen read karo",
            "Meri screen padho", "Screen text read please", "Visible text sunao",
            "Read out the screen", "Screen par kya show ho raha hai read karo",
            "Tell me what is on screen", "Read active window text"
        ).forEach { list.add(it to IntentCategory.SCREEN_READ) }

        listOf(
            "Scroll down", "Neeche scroll karo", "Scroll up", "Oopar scroll karo",
            "Go back", "Piche jao", "Tap submit button", "Click next button",
            "Click allow button", "Scroll down please", "Neeche jao scroll", "Upar scroll karo",
            "Tap continue button", "Click save button", "Back button dabao",
            "Tap back", "Scroll forward", "Click confirm button"
        ).forEach { list.add(it to IntentCategory.UI_INTERACT) }

        // 10. MANAGE_FILES & APP_UNINSTALL (28 variations)
        listOf(
            "Open files", "File manager kholo", "Check downloads folder", "Manage local documents",
            "Files app open karo", "Local files dikhao", "Open document picker", "Browse local files",
            "Open my files", "Downloads files kholo", "File explorer open", "Manage files",
            "Documents folder kholo", "Local documents open karo"
        ).forEach { list.add(it to IntentCategory.MANAGE_FILES) }

        listOf(
            "Uninstall Instagram", "Instagram app hatao", "Open app info for Instagram",
            "Remove Telegram app", "Uninstall Snapchat", "Facebook app uninstall karo",
            "App settings aur uninstall kholo", "Remove game app", "Uninstall Spotify",
            "App hatao device se", "Open uninstall screen for YouTube", "Remove Chrome updates app info",
            "Uninstall this app settings", "Instagram uninstall karna hai"
        ).forEach { list.add(it to IntentCategory.APP_UNINSTALL) }

        // 11. TERMUX_WORKFLOW (36 variations)
        val termuxCmds = listOf(
            "Open Termux", "Termux kholo", "Start python server in Termux",
            "Termux mein local dev server chalao", "Create shell script in Termux",
            "Install package git in Termux", "Check git status in Termux",
            "Diagnose server error in Termux", "Create new python project in Termux",
            "Termux mein node server start karo", "Pkg install python in Termux",
            "Termux mein file banao", "Run bash script in Termux",
            "Termux workspace check karo", "Check local dev server in Termux",
            "Termux terminal open karo", "Termux mein git status dikhao",
            "Start http server via Termux", "Create folder xtray in Termux",
            "Termux package install curl", "Open Termux shell",
            "Diagnose python script in Termux", "Make shell script in Termux",
            "Termux dev server start", "Run git status in Termux",
            "Install nodejs in Termux", "Termux mein naya project banao",
            "Termux mein server roko", "Check Termux directory",
            "Termux python3 version check", "Create test.sh in Termux",
            "Launch Termux app", "Start flask server in Termux",
            "Pkg install vim in Termux", "Termux mein project folder banao",
            "Run local server using Termux"
        )
        termuxCmds.forEach { list.add(it to IntentCategory.TERMUX_WORKFLOW) }

        // 12. MEMORY_SAVE & MEMORY_RECALL (44 variations)
        listOf(
            "Remember my JEE exam is in January", "Yaad rakhna mera physics weak topic optics hai",
            "Save this note to memory", "Note kar lo kal mock test hai",
            "Remember my mentor password hint is physics", "Yaad rakho Ohm law V equals IR",
            "Save memory that chemistry revision is on Sunday", "Note this formula F equals ma",
            "Yaad rakhna mujhe 5 baje uthna hai", "Remember I prefer dark mode",
            "Save this fact to memory", "Note kar lo organic notes page 42",
            "Yaad rakho mera roll number 1042 hai", "Remember tomorrow is math test",
            "Save to local memory: buy graph notebook", "Yaad rakhna capacitance formula Q equals CV",
            "Remember my study goal is 4 hours", "Note this down in memory",
            "Yaad rakho kal coaching class 8 baje hai", "Save memory about electrostatics",
            "Remember to revise thermodynamics", "यह बात याद रखो कल टेस्ट है"
        ).forEach { list.add(it to IntentCategory.MEMORY_SAVE) }

        listOf(
            "What did I ask you to remember", "Maine kya notes save kiye the",
            "Search my memory for optics", "Recall saved formulas", "Mere saved reminders dikhao",
            "Memory mein electrostatics dhundo", "Kya saved hai meri memory mein",
            "Find my saved note on physics", "Recall what I noted yesterday",
            "Search saved memory for roll number", "Maine kya yaad rakhne ko kaha tha",
            "Check memory for mock test", "Saved notes dikhao", "Recall memory about chemistry",
            "Find saved formulas in memory", "Memory search karo thermodynamics",
            "Kya maine kuch save kiya tha", "Show my remembered facts",
            "Recall JEE exam date from memory", "Search local memory for coaching",
            "Maine kaunsa formula note kiya tha", "Recall my study goal memory"
        ).forEach { list.add(it to IntentCategory.MEMORY_RECALL) }

        // 13. JEE_FOCUS_START, JEE_FOCUS_STOP, JEE_REPORT, ROUTINE_RUN (64 variations)
        listOf(
            "Start JEE focus session", "Padhai shuru kar", "Focus mode on karo",
            "Block reels and shorts", "45 minute physics study timer lagao",
            "Activate Krishna focus mode", "पढ़ाई शुरू करो", "रील्स ब्लॉक करो",
            "Start 25 min chemistry study", "Mathematics focus timer chalu karo",
            "JEE study mode start", "Reels block kar do padhai karni hai",
            "Shorts blocker on karo", "Start deep focus for physics",
            "60 minute study session lagao", "Padhai ka time ho gaya focus on karo",
            "Enable distraction shield", "Start revision focus block",
            "45m physics focus start", "Chemistry padhai shuru karo",
            "Maths study timer start", "Block Instagram reels now",
            "Turn on JEE shield", "Start 30 minute study focus"
        ).forEach { list.add(it to IntentCategory.JEE_FOCUS_START) }

        listOf(
            "Stop focus session", "Padhai khatam ho gayi", "End JEE timer",
            "Turn off focus mode", "Stop study timer", "Focus session band karo",
            "End study session now", "Pause JEE focus", "Focus mode off karo",
            "Timer roko padhai ho gayi", "Stop JEE shield session", "Finish study timer"
        ).forEach { list.add(it to IntentCategory.JEE_FOCUS_STOP) }

        listOf(
            "Show JEE study report", "Aaj ki padhai ki report dikhao",
            "How many hours did I study", "Daily distraction and study progress",
            "Meri JEE progress batao", "Study report dikhao",
            "Aaj kitni der padhai hui", "Show daily study analytics",
            "Physics chemistry maths progress report", "Focus shield report dikhao",
            "How much did I study today", "JEE daily report open karo"
        ).forEach { list.add(it to IntentCategory.JEE_REPORT) }

        listOf(
            "Run coding setup routine", "Revision mode lagao", "Execute night routine",
            "Mera study routine chalao", "Start my daily routine", "Run JEE deep study routine",
            "Execute saved routine", "Night revision routine start karo",
            "Coding routine run karo", "Saved routine chala do",
            "Run morning study routine", "Trigger my focus routine",
            "Routine chalao", "Start XTRAY dev routine", "Run my revision routine",
            "Execute approved routine"
        ).forEach { list.add(it to IntentCategory.ROUTINE_RUN) }

        // 14. CANCEL_ABORT & CONVERSATIONAL_QUERY (44 variations)
        listOf(
            "Cancel", "Stop listening", "Abort command", "Rehne do cancel karo",
            "Band karo yeh", "रुको", "Cancel that", "Abort action", "Stop it now",
            "Rehne de bhai", "Mat karo cancel", "Cancel operation", "Stop command",
            "Chhodo rehne do", "Abort current plan", "Cancel kar do", "Stop right now",
            "Never mind cancel", "Kuch nahi cancel", "Ruko mat karo"
        ).forEach { list.add(it to IntentCategory.CANCEL_ABORT) }

        listOf(
            "Who are you", "Tum kaun ho", "Explain Newton second law",
            "Motivate me for JEE", "Tell me a strategy", "Aaj ka plan kya hai",
            "Explain Gauss law simply", "How should I revise organic chemistry",
            "What is inertia", "Give me a physics tip", "Chanakya tum kya kar sakte ho",
            "Explain kinetic energy", "How to stay consistent for JEE", "Tell me about thermodynamics",
            "What is Heisenberg uncertainty principle", "Explain projectile motion",
            "Motivate me for study", "What is Faraday law", "Explain electric flux",
            "How to improve mock test accuracy", "Explain quadratic equations",
            "Give me study advice", "What is momentum conservation", "Explain Bohr model"
        ).forEach { list.add(it to IntentCategory.CONVERSATIONAL_QUERY) }

        return list
    }
}
