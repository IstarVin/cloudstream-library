package com.lagradost.cloudstream3.utils

import java.io.File

/**
 * Logger configuration class
 * Controls logging behavior including console output, file logging, and log levels
 */
data class LoggerConfig(
    /**
     * Minimum log level to output
     * Levels: VERBOSE < DEBUG < INFO < WARN < ERROR < ASSERT
     */
    val minLogLevel: LogLevel = LogLevel.DEBUG,
    
    /**
     * Enable console logging (to System.out/err)
     */
    val enableConsoleLogging: Boolean = true,
    
    /**
     * Enable file logging
     */
    val enableFileLogging: Boolean = false,
    
    /**
     * Directory where log files should be stored
     * Defaults to "./logs"
     */
    val logDirectory: File = File("logs"),
    
    /**
     * Log file name pattern
     * Use %date% for current date in format yyyy-MM-dd
     */
    val logFileNamePattern: String = "app-%date%.log",
    
    /**
     * Maximum size of a single log file in bytes (10MB default)
     * When exceeded, the file will be rotated
     */
    val maxLogFileSize: Long = 10 * 1024 * 1024, // 10 MB
    
    /**
     * Maximum number of rotated log files to keep
     */
    val maxBackupFiles: Int = 5,
    
    /**
     * Include timestamp in log messages
     */
    val includeTimestamp: Boolean = true,
    
    /**
     * Timestamp format (Java SimpleDateFormat pattern)
     */
    val timestampFormat: String = "yyyy-MM-dd HH:mm:ss.SSS",
    
    /**
     * Include thread name in log messages
     */
    val includeThreadName: Boolean = false,
    
    /**
     * Use colored output for console logging
     */
    val useColoredConsoleOutput: Boolean = true,
    
    /**
     * Include stack trace context (file and line number) in logs
     */
    val includeStackTrace: Boolean = false
) {
    init {
        if (enableFileLogging && !logDirectory.exists()) {
            logDirectory.mkdirs()
        }
    }
}

/**
 * Log levels ordered by severity
 */
enum class LogLevel(val priority: Int, val displayName: String, val ansiColor: String = "") {
    VERBOSE(2, "VERBOSE", "\u001B[37m"),      // White
    DEBUG(3, "DEBUG", "\u001B[36m"),          // Cyan
    INFO(4, "INFO", "\u001B[32m"),            // Green
    WARN(5, "WARN", "\u001B[33m"),            // Yellow
    ERROR(6, "ERROR", "\u001B[31m"),          // Red
    ASSERT(7, "ASSERT", "\u001B[35m");        // Magenta
    
    companion object {
        const val ANSI_RESET = "\u001B[0m"
    }
}
