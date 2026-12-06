package com.melo.desktop.byedpi

import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Менеджер обхода DPI (ByeDPI) на ПК.
 * По умолчанию работает на 127.0.0.1:1080.
 */
object ByeDpiManager {

    // Порт, на котором слушает Socks5DohProxy для приложения Melo
    const val DEFAULT_PORT = 1082
    const val DEFAULT_HOST = "127.0.0.1"

    // Порт, на котором запускается ciadpi для десинхронизации пакетов
    const val UPSTREAM_CIADPI_PORT = 1081

    /** Проверенная стратегия обхода DPI для YouTube / SoundCloud в РФ. */
    const val DEFAULT_CMD = "-Kt,h -d1 -s1+s -s3+s -s6+s -s9+s -s12+s -s15+s -s20+s -s30+s"

    @Volatile
    private var process: Process? = null

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    private var lastPortCheckTime: Long = 0L
    @Volatile
    private var cachedPortOpen: Boolean = false
    private const val PORT_CACHE_TTL_MS = 3000L

    /** Проверяет, слушает ли локальный SOCKS5 порт 1080. */
    fun isPortOpen(host: String = DEFAULT_HOST, port: Int = DEFAULT_PORT, force: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!force && (now - lastPortCheckTime < PORT_CACHE_TTL_MS)) {
            return cachedPortOpen
        }
        val open = try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 100)
                true
            }
        } catch (_: Exception) {
            false
        }
        cachedPortOpen = open
        lastPortCheckTime = now
        return open
    }

    /** Проверяет, активен ли ByeDPI (процесс ciadpi + SOCKS5 DoH-посредник на 1082). */
    fun isRunning(force: Boolean = false): Boolean {
        val proxyUp = isPortOpen(force = force)
        if (!proxyUp) return false
        if (process != null && process!!.isAlive) return true
        return true
    }

    /** Запускает локальный бинарник ciadpi.exe, если доступен. */
    fun start(customCmd: String? = null): Boolean {
        if (!isEnabled) return false
        if (isPortOpen(port = UPSTREAM_CIADPI_PORT)) {
            println("[ByeDpiManager] ciadpi port $UPSTREAM_CIADPI_PORT is already active, reusing.")
            Socks5DohProxy.start()
            return true
        }

        val binary = findCiadpiBinary() ?: run {
            println("[ByeDpiManager] ciadpi binary not found in ~/.melo/bin. Direct connection will be used.")
            return false
        }

        return try {
            val cmdLine = customCmd ?: DEFAULT_CMD
            val args = mutableListOf(binary.absolutePath, "-i", DEFAULT_HOST, "-p", UPSTREAM_CIADPI_PORT.toString())
            args.addAll(shellSplit(cmdLine))

            val pb = ProcessBuilder(args)
            pb.redirectErrorStream(true)
            process = pb.start()

            // Ждём 500мс для старта ciadpi
            Thread.sleep(500)
            val started = isPortOpen(port = UPSTREAM_CIADPI_PORT)
            println("[ByeDpiManager] Started ciadpi on $UPSTREAM_CIADPI_PORT (PID=${process?.pid()}): success=$started")
            
            // Запускаем локальный SOCKS5 DoH-посредник на DEFAULT_PORT (1082)
            Socks5DohProxy.start()
            started
        } catch (e: Exception) {
            System.err.println("[ByeDpiManager] Failed to start ciadpi: ${e.message}")
            false
        }
    }

    fun stop() {
        Socks5DohProxy.stop()
        process?.let {
            try {
                it.destroyForcibly()
            } catch (_: Exception) {}
        }
        process = null
    }

    val isWindows: Boolean =
        System.getProperty("os.name", "").lowercase().contains("win")

    private fun findCiadpiBinary(): File? {
        val userHome = System.getProperty("user.home")
        val meloBin = File(userHome, ".melo/bin")
        val exeName = if (isWindows) "ciadpi.exe" else "ciadpi"
        val targetFile = File(meloBin, exeName)

        // 1. Если бинарник уже извлечён или существует в ~/.melo/bin
        if (targetFile.exists() && targetFile.canExecute()) {
            return targetFile
        }

        // 2. Автоматическая распаковка из ресурсов jar/app (только для Windows сейчас)
        if (isWindows) {
            try {
                meloBin.mkdirs()
                val resourcePath = "/bin/windows/ciadpi.exe"
                val stream = javaClass.getResourceAsStream(resourcePath)
                if (stream != null) {
                    stream.use { input ->
                        targetFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    targetFile.setExecutable(true, false)
                    if (targetFile.exists()) {
                        println("[ByeDpiManager] Extracted embedded ciadpi.exe to ${targetFile.absolutePath}")
                        return targetFile
                    }
                }
            } catch (e: Exception) {
                System.err.println("[ByeDpiManager] Failed to extract ciadpi resource: ${e.message}")
            }
        }

        val candidates = listOf(
            targetFile,
            File("tools/$exeName"),
            File("bin/$exeName"),
        )
        return candidates.firstOrNull { it.exists() && it.canExecute() }
    }

    private fun shellSplit(cmd: String): List<String> {
        val args = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var escaped = false

        for (c in cmd) {
            when {
                escaped -> {
                    current.append(c)
                    escaped = false
                }
                c == '\\' -> escaped = true
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                c.isWhitespace() && !inSingle && !inDouble -> {
                    if (current.isNotEmpty()) {
                        args.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(c)
            }
        }
        if (current.isNotEmpty()) {
            args.add(current.toString())
        }
        return args
    }

    init {
        Runtime.getRuntime().addShutdownHook(Thread {
            stop()
        })
    }
}
