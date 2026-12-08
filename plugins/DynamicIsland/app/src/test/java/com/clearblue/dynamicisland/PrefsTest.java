package com.clearblue.dynamicisland;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PrefsTest {

    private Context c;

    @Before
    public void setUp() {
        c = RuntimeEnvironment.getApplication();
    }

    @Test
    public void defaultsAreSane() {
        assertFalse(Prefs.enabled(c));
        assertEquals(6, Prefs.offsetY(c));
        assertEquals(34, Prefs.pillHeight(c));
        assertEquals(104, Prefs.pillWidth(c));
        assertEquals(0, Prefs.radius(c));
        assertEquals(100, Math.round(Prefs.speed(c) * 100));
        assertEquals(6, Prefs.COLORS.length);
    }

    @Test
    public void valuesPersist() {
        Prefs.setEnabled(c, true);
        Prefs.setOffsetY(c, 76);
        Prefs.setPillWidth(c, 150);
        Prefs.setPillHeight(c, 44);
        Prefs.setRadius(c, 16);
        Prefs.setSpeed(c, 140);
        Prefs.setColorIndex(c, 3);
        Prefs.setTimerSeconds(c, 300);

        assertTrue(Prefs.enabled(c));
        assertEquals(76, Prefs.offsetY(c));
        assertEquals(150, Prefs.pillWidth(c));
        assertEquals(44, Prefs.pillHeight(c));
        assertEquals(16, Prefs.radius(c));
        assertEquals(140, Math.round(Prefs.speed(c) * 100));
        assertEquals(3, Prefs.colorIndex(c));
        assertEquals(Prefs.COLORS[3], Prefs.color(c));
        assertEquals(300, Prefs.timerSeconds(c));
    }

    @Test
    public void activityTogglesAreIndependent() {
        Prefs.setActivity(c, "act_music", false);
        assertFalse(Prefs.showMusic(c));
        assertTrue(Prefs.showBattery(c));
        assertTrue(Prefs.showTimer(c));
        assertTrue(Prefs.showNotif(c));
        assertTrue(Prefs.showCall(c));
        Prefs.setActivity(c, "act_music", true);
        assertTrue(Prefs.showMusic(c));
    }

    @Test
    public void offsetIsClampedToUsableRange() {
        Prefs.setOffsetY(c, -20);
        assertEquals(0, Prefs.offsetY(c));
        Prefs.setOffsetY(c, 9999);
        assertEquals(240, Prefs.offsetY(c));
    }

    @Test
    public void pillItemDefaultsAreSafe() {
        IslandPill.Item it = new IslandPill.Item();
        assertEquals(IslandPill.Item.KIND_PLAIN, it.kind);
        assertEquals(-1f, it.progress, 0.001f);
        assertEquals("", it.title);
    }
}
