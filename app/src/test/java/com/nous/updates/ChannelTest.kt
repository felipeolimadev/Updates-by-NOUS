package com.nous.updates
import org.junit.Assert.*
import org.junit.Test
class ChannelTest {
    @Test fun channels() {
        assertEquals("main", channelFor("ci-33-1","a".repeat(40),"Orbit.apk",true))
        assertEquals("lens-next", channelFor("lens-next-ci-22-1","a".repeat(40),"LensNext-Lab-22-1.apk",true))
        assertEquals("spatial-sample", channelFor("spatial-sample-ci-106-1","main","NOUS-Spatial-Sample-106-1.apk",true))
        assertEquals("feature-x", channelFor("ci-1-1","feature-x","Orbit.apk",true))
        assertEquals("stable", channelFor("v1.0.0","main","app-debug.apk",false))
        assertEquals("preview", channelFor("preview-1-1","main","Updates-preview.apk",true))
        assertEquals("com.nous.camera.next",specFor(apps.first(),"lens-next","LensNext-Lab-22-1.apk").pkg)
    }
}
