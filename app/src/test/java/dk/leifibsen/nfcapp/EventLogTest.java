package dk.leifibsen.nfcapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TabHost;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowTabHost;

@RunWith(RobolectricTestRunner.class)
public class EventLogTest {
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("nfc_event_log", Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @Test
    public void storesAllEntries() {
        EventLog log = new EventLog(context);
        log.add(EventLog.Action.READ, true, "ID 1", "https://one.example");
        log.add(EventLog.Action.ERASE, false, "ID 2", "");

        assertEquals(2, log.getEntries().size());
    }

    @Test
    public void keepsOnlyTenNewestEntries() {
        EventLog log = new EventLog(context);
        for (int index = 1; index <= 12; index++) {
            log.add(EventLog.Action.READ, true, "ID " + index, "");
        }

        assertEquals(10, log.getEntries().size());
        assertEquals("ID 12", log.getEntries().get(0).getTagId());
        assertEquals("ID 3", log.getEntries().get(9).getTagId());
    }

    @Test
    public void showsAllEntriesInActivity() {
        EventLog log = new EventLog(context);
        log.add(EventLog.Action.READ, true, "ID 1", "https://one.example");
        log.add(EventLog.Action.READ, true, "ID 2", "https://two.example");
        log.add(EventLog.Action.ERASE, true, "ID 3", "");

        MainActivity activity = Robolectric.buildActivity(MainActivity.class).create().get();
        LinearLayout container = activity.findViewById(R.id.log_container);
        TabHost tabs = activity.findViewById(R.id.tab_host);

        ShadowTabHost shadowTabs = Shadow.extract(tabs);
        assertNotNull(shadowTabs.getSpecByTag("reading"));
        assertNotNull(shadowTabs.getSpecByTag("deletion"));
        assertEquals(3, container.getChildCount());
        tabs.setCurrentTab(1);
        assertEquals(3, container.getChildCount());
    }
}
