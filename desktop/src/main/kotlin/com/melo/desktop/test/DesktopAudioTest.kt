package com.melo.desktop.test

import com.melo.desktop.byedpi.ByeDpiManager
import com.melo.desktop.extractor.DesktopExtractor
import com.melo.desktop.net.DesktopMeloNet
import com.melo.desktop.storage.DesktopStorage
import com.melo.desktop.storage.DpiEngine
import kotlinx.coroutines.runBlocking
import okhttp3.Request

fun main() {
    println("=== STARTING FULL END-TO-END DESKTOP AUDIO TEST ===")
    
    // 1. Force BYEDPI engine
    DesktopStorage.dpiEngine.value = DpiEngine.BYEDPI
    ByeDpiManager.isEnabled = true
    
    val started = ByeDpiManager.start()
    println("[Test] ByeDpiManager.start(): $started, isRunning=${ByeDpiManager.isRunning()}")
    
    // 2. Ensure extractor initialized
    DesktopExtractor.ensureInit()
    
    // 3. Resolve a real popular YouTube track
    val testUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    println("[Test] Resolving track: $testUrl ...")
    val t0 = System.currentTimeMillis()
    try {
        val resolved = runBlocking {
            DesktopExtractor.resolveAudioUrl(testUrl)
        }
        val tResolve = System.currentTimeMillis() - t0
        println("[Test] RESOLVED in ${tResolve}ms:")
        println("       Title: ${resolved.title}")
        println("       Audio URL: ${resolved.audioUrl.take(80)}...")
        
        // 4. Test LocalStreamServer with JavaFX Media simulation
        com.melo.desktop.audio.LocalStreamServer.start()
        val streamUrl = com.melo.desktop.audio.LocalStreamServer.proxyUrl(resolved.audioUrl, testUrl)
        println("[Test] Testing LocalStreamServer: $streamUrl")
        
        // Simulating JavaFX MediaPlayer initial probe request
        val localReq = Request.Builder()
            .url(streamUrl)
            .header("Range", "bytes=0-")
            .header("User-Agent", "JavaFX/21.0.5")
            .build()
            
        val tStream0 = System.currentTimeMillis()
        val plainClient = okhttp3.OkHttpClient()
        plainClient.newCall(localReq).execute().use { resp ->
            val tStream = System.currentTimeMillis() - tStream0
            println("[Test] LOCAL PROXY RESP in ${tStream}ms: HTTP ${resp.code} ${resp.message}")
            println("       Content-Type: ${resp.header("Content-Type")}")
            println("       Content-Range: ${resp.header("Content-Range")}")
            println("       Content-Length: ${resp.header("Content-Length")}")
            val input = resp.body?.byteStream()
            val buf = ByteArray(65536)
            val read = input?.read(buf) ?: -1
            println("       First chunk read: $read bytes")
            if (resp.code in 200..206 && read > 0) {
                println("[Test] SUCCESS: LocalStreamServer streamed real bytes successfully!")
            } else {
                println("[Test] ERROR: Failed streaming from LocalStreamServer")
            }
        }
    } catch (e: Throwable) {
        println("[Test] FAILED: ${e.javaClass.simpleName}: ${e.message}")
        e.printStackTrace()
    } finally {
        ByeDpiManager.stop()
        System.exit(0)
    }
}
