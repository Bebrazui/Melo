package com.melo.music.sync

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSyncManagerTest {

    @Test
    fun `extracts tracks only from musicPlaylistShelfRenderer and ignores recommendations`() {
        val json = JSONObject(
            """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "secondaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicPlaylistShelfRenderer": {
                            "playlistId": "LM",
                            "contents": [
                              {
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "aaaaaaaaaaa" },
                                  "flexColumns": [
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": { "runs": [{ "text": "Real Liked Song" }] }
                                      }
                                    },
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": { "runs": [{ "text": "Real Artist" }, { "text": " • " }, { "text": "3:15" }] }
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        },
                        {
                          "musicShelfRenderer": {
                            "title": { "runs": [{ "text": "Рекомендуемые" }] },
                            "contents": [
                              {
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "bbbbbbbbbbb" },
                                  "flexColumns": [
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": { "runs": [{ "text": "Капибара" }] }
                                      }
                                    },
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": { "runs": [{ "text": "Random Meme" }] }
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent(),
        )

        val tracks = YouTubeSyncManager.extractPlaylistTracksFromBrowseJson(json)
        assertEquals(1, tracks.size)
        assertEquals("Real Liked Song", tracks[0].title)
        assertEquals("Real Artist", tracks[0].uploader)
        assertEquals("https://music.youtube.com/watch?v=aaaaaaaaaaa", tracks[0].url)
    }

    @Test
    fun `empty musicPlaylistShelfRenderer returns empty list even with suggestions`() {
        val json = JSONObject(
            """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "secondaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicPlaylistShelfRenderer": {
                            "playlistId": "LM",
                            "contents": []
                          }
                        },
                        {
                          "musicShelfRenderer": {
                            "contents": [
                              {
                                "musicResponsiveListItemRenderer": {
                                  "playlistItemData": { "videoId": "ccccccccccc" },
                                  "flexColumns": [
                                    {
                                      "musicResponsiveListItemFlexColumnRenderer": {
                                        "text": { "runs": [{ "text": "Слава боссу" }] }
                                      }
                                    }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent(),
        )

        val tracks = YouTubeSyncManager.extractPlaylistTracksFromBrowseJson(json)
        assertTrue(tracks.isEmpty())
    }
}
