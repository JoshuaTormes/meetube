package com.liskovsoft.smartyoutubetv2.common.misc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** FORK(phone playlists): a dragged card's new place is the playlist's order from then on. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE, application = Application.class)
public class PhonePlaylistsTest {
    private Context mContext;
    private String mPlaylist;

    @Before
    public void setUp() {
        mContext = RuntimeEnvironment.getApplication();
        mContext.getSharedPreferences("phone_playlists", Context.MODE_PRIVATE).edit().clear().commit();
        mPlaylist = PhonePlaylists.create(mContext, "Test");
        for (String id : new String[] {"a", "b", "c", "d"}) {
            Video video = new Video();
            video.videoId = id;
            video.title = "title " + id;
            PhonePlaylists.add(mContext, mPlaylist, video);
        }
    }

    @Test
    public void secondToFirst() {
        assertTrue(PhonePlaylists.reorder(mContext, mPlaylist, Arrays.asList("b", "a", "c", "d")));
        assertEquals(Arrays.asList("b", "a", "c", "d"), ids());
        assertEquals("title b", PhonePlaylists.videos(mContext, mPlaylist).get(0).title); // the whole entry moved
    }

    @Test
    public void aVideoLeftOutKeepsItsPlace() {
        // The grid hid "b": "d" goes first, "a" and "c" follow it in the other two places.
        assertTrue(PhonePlaylists.reorder(mContext, mPlaylist, Arrays.asList("d", "a", "c")));
        assertEquals(Arrays.asList("d", "b", "a", "c"), ids());
    }

    @Test
    public void sameOrderChangesNothing() {
        assertFalse(PhonePlaylists.reorder(mContext, mPlaylist, Arrays.asList("a", "b", "c", "d")));
        assertEquals(Arrays.asList("a", "b", "c", "d"), ids());
    }

    @Test
    public void unknownPlaylistChangesNothing() {
        assertFalse(PhonePlaylists.reorder(mContext, PhonePlaylists.PREFIX + "none", Arrays.asList("b", "a")));
        assertEquals(Arrays.asList("a", "b", "c", "d"), ids());
    }

    private List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (Video video : PhonePlaylists.videos(mContext, mPlaylist)) {
            ids.add(video.videoId);
        }
        return ids;
    }
}
