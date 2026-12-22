package com.jarvis.assistant.automation.command

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalRequestTest {
    private fun expect(result: LocalRequest, vararg phrases: String) {
        for (phrase in phrases) assertEquals(phrase, result, LocalRequest.parse(phrase))
    }

    @Test fun explicitStop() = expect(LocalRequest.Stop,
        "Stop task", "Jarvis, ruko!", "काम रोक दो।", "RUK JAO", "cancel automation", "हे जार्विस, बस करो")
    @Test fun onlyExactCommands() = expect(LocalRequest.Unknown,
        "don't stop", "stop motion", "Wi-Fi settings mat kholo", "Explain stop", "open settings",
        "please read: stop", "Stop\nopen browser", "Stop and send", "Play a video", "वाईफाई सेटिंग्स मत खोलो")
    @Test fun onlySettings() {
        expect(LocalRequest.Wifi, "open WIFI settings", "Wi-Fi settings kholo", "वाईफाई सेटिंग्स खोलो")
        expect(LocalRequest.Bluetooth, "open bluetooth settings", "bluetooth settings kholo", "ब्लूटूथ सेटिंग्स खोलो")
    }
    @Test fun exactTopic() {
        expect(LocalRequest.Search("stop motion"), "YouTube pe stop motion search karo", "search YouTube for stop motion")
        expect(LocalRequest.Search("Ghost Builds"), "यूट्यूब पर Ghost Builds खोजो", "search Ghost Builds on youtube")
        expect(LocalRequest.Search("play store tips"), "YouTube par play store tips dhundo")
        expect(LocalRequest.MissingTopic, "youtube pe search karo", "Search YouTube for", "यूट्यूब पर खोजो")
    }
    @Test fun offlineStatus() {
        expect(LocalRequest.Connection, "status", "Accessibility status", "स्टेटस")
        expect(LocalRequest.Clock, "time", "कितने बजे हैं", "Time kya hai?")
        expect(LocalRequest.Help, "help", "madad", "मदद")
    }
}
