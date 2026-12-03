package org.example.app.ui.call

import kotlin.test.Test
import kotlin.test.assertEquals

class CallAccessTest {
    @Test
    fun grantedStartsTheCall() {
        assertEquals(CallAccessStep.Start, CallAccessPolicy.decide(video = false, microphoneGranted = true, cameraGranted = false))
        assertEquals(CallAccessStep.Start, CallAccessPolicy.decide(video = true, microphoneGranted = true, cameraGranted = true))
    }

    @Test
    fun aMissingMicrophoneIsAskedFirst() {
        assertEquals(CallAccessStep.Ask(CallAccessKind.Microphone), CallAccessPolicy.decide(false, microphoneGranted = false, cameraGranted = false))
        assertEquals(CallAccessStep.Ask(CallAccessKind.Microphone), CallAccessPolicy.decide(true, microphoneGranted = false, cameraGranted = false))
    }

    @Test
    fun videoAsksForTheCameraAfterTheMicrophone() {
        assertEquals(CallAccessStep.Ask(CallAccessKind.Camera), CallAccessPolicy.decide(true, microphoneGranted = true, cameraGranted = false))
        // An audio call never asks for the camera.
        assertEquals(CallAccessStep.Start, CallAccessPolicy.decide(false, microphoneGranted = true, cameraGranted = false))
    }

    @Test
    fun aRefusalShowsTheDialog() {
        assertEquals(
            CallAccessStep.Blocked(CallAccessKind.Microphone),
            CallAccessPolicy.decide(false, microphoneGranted = false, cameraGranted = false, microphoneAsked = true),
        )
        assertEquals(
            CallAccessStep.Blocked(CallAccessKind.Camera),
            CallAccessPolicy.decide(true, microphoneGranted = true, cameraGranted = false, cameraAsked = true),
        )
    }

    @Test
    fun answeringAVideoCallWithTheCameraRefusedGoesOnWithTheCameraOff() {
        assertEquals(
            CallAccessStep.StartWithoutCamera,
            CallAccessPolicy.decide(true, microphoneGranted = true, cameraGranted = false, cameraAsked = true, answering = true),
        )
        // Not asked yet: ask first, even when answering.
        assertEquals(CallAccessStep.Ask(CallAccessKind.Camera), CallAccessPolicy.decide(true, true, false, answering = true))
        // A refused microphone still blocks an answer.
        assertEquals(
            CallAccessStep.Blocked(CallAccessKind.Microphone),
            CallAccessPolicy.decide(true, microphoneGranted = false, cameraGranted = true, microphoneAsked = true, answering = true),
        )
    }

    @Test
    fun answeringWithTheCameraRefusedGivesTheActionCameraOff() {
        val f = Fake(mic = true, cam = false, answer = false)
        val seen = mutableListOf<Boolean>()
        f.access.run(video = true, answering = true) { seen += it }
        assertEquals(listOf(false), seen)
        assertEquals(emptyList(), f.blocked)
    }

    private class Fake(var mic: Boolean, var cam: Boolean, val answer: Boolean) {
        val asked = mutableListOf<CallAccessKind>()
        val blocked = mutableListOf<CallAccessKind>()
        var started = 0
        val access = CallAccess(
            isGranted = { if (it == CallAccessKind.Microphone) mic else cam },
            request = { kind, result ->
                asked += kind
                if (answer) { if (kind == CallAccessKind.Microphone) mic = true else cam = true }
                result(answer)
            },
            onBlocked = { blocked += it },
        )
    }

    @Test
    fun grantedAtOnceStartsWithoutAsking() {
        val f = Fake(mic = true, cam = true, answer = false)
        f.access.run(video = true) { f.started++ }
        assertEquals(1, f.started)
        assertEquals(emptyList(), f.asked)
    }

    @Test
    fun aVideoCallAsksForBothThenStarts() {
        val f = Fake(mic = false, cam = false, answer = true)
        f.access.run(video = true) { f.started++ }
        assertEquals(listOf(CallAccessKind.Microphone, CallAccessKind.Camera), f.asked)
        assertEquals(1, f.started)
        assertEquals(emptyList(), f.blocked)
    }

    @Test
    fun aDeniedMicrophoneDoesNotStartTheCall() {
        val f = Fake(mic = false, cam = false, answer = false)
        f.access.run(video = false) { f.started++ }
        assertEquals(0, f.started)
        assertEquals(listOf(CallAccessKind.Microphone), f.blocked)
    }

    @Test
    fun aDeniedCameraDoesNotStartAVideoCall() {
        val f = Fake(mic = true, cam = false, answer = false)
        f.access.run(video = true) { f.started++ }
        assertEquals(0, f.started)
        assertEquals(listOf(CallAccessKind.Camera), f.blocked)
    }
}
