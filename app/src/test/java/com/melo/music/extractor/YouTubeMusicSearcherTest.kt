package com.melo.music.extractor

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class YouTubeMusicSearcherTest {

    @Test
    fun `single with artist link in subtitle is parsed as ALBUM, not ARTIST`() {
        val json = JSONObject(
            """
            {
              "flexColumns": [
                {
                  "musicResponsiveListItemFlexColumnRenderer": {
                    "text": { "runs": [{ "text": "Городские" }] }
                  }
                },
                {
                  "musicResponsiveListItemFlexColumnRenderer": {
                    "text": {
                      "runs": [
                        { "text": "Сингл" },
                        { "text": " • " },
                        {
                          "text": "5opka",
                          "navigationEndpoint": {
                            "browseEndpoint": {
                              "browseId": "UC8tsAVmCKtT7SwFxqWUHPdg",
                              "browseEndpointContextSupportedConfigs": {
                                "browseEndpointContextMusicConfig": {
                                  "pageType": "MUSIC_PAGE_TYPE_ARTIST"
                                }
                              }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
              ],
              "navigationEndpoint": {
                "browseEndpoint": {
                  "browseId": "MPREb_single123",
                  "browseEndpointContextSupportedConfigs": {
                    "browseEndpointContextMusicConfig": {
                      "pageType": "MUSIC_PAGE_TYPE_ALBUM"
                    }
                  }
                }
              }
            }
            """.trimIndent(),
        )

        val item = YouTubeMusicSearcher.parseListItem(json)
        assertNotNull(item)
        assertEquals(ItemKind.ALBUM, item!!.kind)
        assertEquals("Городские", item.title)
        assertEquals("5opka", item.uploader)
    }

    @Test
    fun `track with artist link in subtitle is parsed as TRACK with duration`() {
        val json = JSONObject(
            """
            {
              "playlistItemData": { "videoId": "WxlDTPBNrTM" },
              "flexColumns": [
                {
                  "musicResponsiveListItemFlexColumnRenderer": {
                    "text": { "runs": [{ "text": "Городские" }] }
                  }
                },
                {
                  "musicResponsiveListItemFlexColumnRenderer": {
                    "text": {
                      "runs": [
                        { "text": "Композиция" },
                        { "text": " • " },
                        {
                          "text": "5opka",
                          "navigationEndpoint": {
                            "browseEndpoint": {
                              "browseId": "UC8tsAVmCKtT7SwFxqWUHPdg",
                              "browseEndpointContextSupportedConfigs": {
                                "browseEndpointContextMusicConfig": {
                                  "pageType": "MUSIC_PAGE_TYPE_ARTIST"
                                }
                              }
                            }
                          }
                        },
                        { "text": " • " },
                        { "text": "2:34" }
                      ]
                    }
                  }
                }
              ]
            }
            """.trimIndent(),
        )

        val item = YouTubeMusicSearcher.parseListItem(json)
        assertNotNull(item)
        assertEquals(ItemKind.TRACK, item!!.kind)
        assertEquals("5opka", item.uploader)
        assertEquals(154L, item.durationSeconds)
    }

    @Test
    fun `real artist row is parsed as ARTIST`() {
        val json = JSONObject(
            """
            {
              "flexColumns": [
                {
                  "musicResponsiveListItemFlexColumnRenderer": {
                    "text": { "runs": [{ "text": "MellSher" }] }
                  }
                },
                {
                  "musicResponsiveListItemFlexColumnRenderer": {
                    "text": {
                      "runs": [
                        { "text": "Исполнитель" },
                        { "text": " • " },
                        { "text": "346 тыс. слушателей в месяц" }
                      ]
                    }
                  }
                }
              ],
              "navigationEndpoint": {
                "browseEndpoint": {
                  "browseId": "UC1r1J7aM3GAyb5DD7roeYgw",
                  "browseEndpointContextSupportedConfigs": {
                    "browseEndpointContextMusicConfig": {
                      "pageType": "MUSIC_PAGE_TYPE_ARTIST"
                    }
                  }
                }
              }
            }
            """.trimIndent(),
        )

        val item = YouTubeMusicSearcher.parseListItem(json)
        assertNotNull(item)
        assertEquals(ItemKind.ARTIST, item!!.kind)
        assertEquals("MellSher", item.title)
        assertEquals("https://music.youtube.com/channel/UC1r1J7aM3GAyb5DD7roeYgw", item.url)
    }
}
