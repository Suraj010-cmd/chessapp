package com.openchess.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream

private const val TAG = "UciEngine"
// --- FINAL FIX: Use the standard .so naming convention ---
private const val ENGINE_BINARY_NAME = "libstockfish.so"

/**
 * A low-level class that directly manages the Stockfish process, I/O streams,
 * and parsing of the UCI protocol.
 */
class UciEngine(
    private val scope: CoroutineScope,
    private val context: Context
) {
    private var engineProcess: Process? = null
    private var engineInput: OutputStream? = null
    private var readerJob: Job? = null

    private val _uciOutput = MutableSharedFlow<String>()
    val uciOutput = _uciOutput.asSharedFlow()

    fun initialize() {
        scope.launch(Dispatchers.IO) {
            try {
                // The engine is now installed by the OS in the native library directory.
                // We just need to get the path to it and run it directly.
                val engineFile = File(context.applicationInfo.nativeLibraryDir, ENGINE_BINARY_NAME)

                if (!engineFile.exists()) {
                    Log.e(TAG, "FATAL: Engine binary not found at ${engineFile.absolutePath}. Ensure it is named libstockfish.so and is in the correct app/src/main/jniLibs/<architecture>/ folder.")
                    return@launch
                }

                // Start the process from the correct, executable location.
                val processBuilder = ProcessBuilder(engineFile.absolutePath)
                val process = processBuilder.start()
                engineProcess = process
                engineInput = process.outputStream
                startReadingOutput()

                Log.i(TAG, "Engine process started successfully from ${engineFile.absolutePath}")

            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize engine process", e)
            }
        }
    }

    private fun startReadingOutput() {
        val reader = BufferedReader(InputStreamReader(engineProcess?.inputStream))
        readerJob = scope.launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    if (line.isNotBlank()) {
                        _uciOutput.emit(line)
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.e(TAG, "Error reading engine output", e)
                }
            } finally {
                Log.i(TAG, "Engine output reader stopped.")
            }
        }
    }

    fun sendCommand(command: String) {
        scope.launch(Dispatchers.IO) {
            try {
                engineInput?.let {
                    it.write("$command\n".toByteArray())
                    it.flush()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send command: '$command'", e)
            }
        }
    }

    fun shutdown() {
        Log.i(TAG, "Shutting down engine.")
        sendCommand("quit")
        readerJob?.cancel()
        engineProcess?.destroy()
        engineInput = null
        engineProcess = null
    }
}

