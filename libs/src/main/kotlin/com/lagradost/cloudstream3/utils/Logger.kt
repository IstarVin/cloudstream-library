package com.lagradost.cloudstream3.utils

import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Central logging utility with configurable output destinations
 * Supports both console and file logging with rotation
 */
object Logger {
    private var config: LoggerConfig = LoggerConfig()
    private val lock = ReentrantReadWriteLock()
    private var currentLogFile: File? = null
    private var logWriter: PrintWriter? = null
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd")
    private var lastLogDate: String = ""
    
    /**
     * Configure the logger
     * This should be called early in application startup
     */
    fun configure(newConfig: LoggerConfig) {
        lock.write {
            // Close existing file writer if any
            logWriter?.close()
            logWriter = null
            
            config = newConfig
            
            if (config.enableFileLogging) {
                initializeLogFile()
            }
        }
    }
    
    /**
     * Get current configuration (read-only copy)
     */
    fun getConfig(): LoggerConfig = lock.read { config.copy() }
    
    /**
     * Initialize or rotate log file
     */
    private fun initializeLogFile() {
        val currentDate = dateFormatter.format(Date())
        val logFileName = config.logFileNamePattern.replace("%date%", currentDate)
        currentLogFile = File(config.logDirectory, logFileName)
        
        // Check if file needs rotation due to size
        if (currentLogFile!!.exists() && currentLogFile!!.length() > config.maxLogFileSize) {
            rotateLogFile(currentLogFile!!)
        }
        
        // Create or append to log file
        logWriter = PrintWriter(FileWriter(currentLogFile, true), true)
        lastLogDate = currentDate
    }
    
    /**
     * Rotate log file when it exceeds max size
     */
    private fun rotateLogFile(file: File) {
        logWriter?.close()
        
        // Shift existing backup files
        for (i in config.maxBackupFiles - 1 downTo 1) {
            val oldFile = File(file.parent, "${file.name}.$i")
            val newFile = File(file.parent, "${file.name}.${i + 1}")
            if (oldFile.exists()) {
                if (newFile.exists()) {
                    newFile.delete()
                }
                oldFile.renameTo(newFile)
            }
        }
        
        // Rename current file to .1
        val backupFile = File(file.parent, "${file.name}.1")
        if (backupFile.exists()) {
            backupFile.delete()
        }
        file.renameTo(backupFile)
    }
    
    /**
     * Check if log file needs date-based rotation
     */
    private fun checkDateRotation() {
        if (!config.enableFileLogging) return
        
        val currentDate = dateFormatter.format(Date())
        if (currentDate != lastLogDate) {
            logWriter?.close()
            initializeLogFile()
        }
    }
    
    /**
     * Format a log message with timestamp, thread info, etc.
     */
    private fun formatMessage(level: LogLevel, tag: String, message: String, includeColor: Boolean = false): String {
        val builder = StringBuilder()
        
        // Add timestamp
        if (config.includeTimestamp) {
            val timestamp = SimpleDateFormat(config.timestampFormat).format(Date())
            builder.append(timestamp).append(" ")
        }
        
        // Add color for console if enabled
        val colorStart = if (includeColor && config.useColoredConsoleOutput) level.ansiColor else ""
        val colorEnd = if (includeColor && config.useColoredConsoleOutput) LogLevel.ANSI_RESET else ""
        
        // Add level
        builder.append(colorStart)
        builder.append(String.format("%-7s", level.displayName))
        
        // Add thread name
        if (config.includeThreadName) {
            builder.append(" [${Thread.currentThread().name}]")
        }
        
        // Add tag
        builder.append(" [$tag]")
        builder.append(colorEnd)
        
        // Add stack trace info if enabled
        if (config.includeStackTrace) {
            val stackTrace = Thread.currentThread().stackTrace
            // Skip Logger class and Log class frames
            val callerFrame = stackTrace.firstOrNull { 
                !it.className.contains("Logger") && 
                !it.className.contains("android.util.Log") &&
                it.className != "java.lang.Thread"
            }
            if (callerFrame != null) {
                builder.append(" (${callerFrame.fileName}:${callerFrame.lineNumber})")
            }
        }
        
        builder.append(": ").append(message)
        
        return builder.toString()
    }
    
    /**
     * Log a message at the specified level
     */
    fun log(level: LogLevel, tag: String, message: String, throwable: Throwable? = null) {
        lock.read {
            // Check if log level is enabled
            if (level.priority < config.minLogLevel.priority) {
                return
            }
            
            val formattedMessage = formatMessage(level, tag, message, includeColor = true)
            val formattedMessageNoColor = formatMessage(level, tag, message, includeColor = false)
            
            // Console logging
            if (config.enableConsoleLogging) {
                when (level) {
                    LogLevel.ERROR, LogLevel.ASSERT -> System.err.println(formattedMessage)
                    else -> println(formattedMessage)
                }
                
                // Print throwable to console
                throwable?.printStackTrace(System.err)
            }
            
            // File logging
            if (config.enableFileLogging) {
                try {
                    checkDateRotation()
                    
                    logWriter?.println(formattedMessageNoColor)
                    
                    // Print throwable to file
                    throwable?.printStackTrace(logWriter)
                    
                    // Check file size for rotation
                    if (currentLogFile?.exists() == true && 
                        currentLogFile!!.length() > config.maxLogFileSize) {
                        rotateLogFile(currentLogFile!!)
                        initializeLogFile()
                    }
                } catch (e: Exception) {
                    // Fallback to console if file logging fails
                    System.err.println("Failed to write to log file: ${e.message}")
                }
            }
        }
    }
    
    /**
     * Verbose log
     */
    fun v(tag: String, message: String) = log(LogLevel.VERBOSE, tag, message)
    
    /**
     * Debug log
     */
    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message)
    
    /**
     * Info log
     */
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    
    /**
     * Warning log
     */
    fun w(tag: String, message: String) = log(LogLevel.WARN, tag, message)
    
    /**
     * Error log
     */
    fun e(tag: String, message: String, throwable: Throwable? = null) = log(LogLevel.ERROR, tag, message, throwable)
    
    /**
     * Assert log (WTF - What a Terrible Failure)
     */
    fun wtf(tag: String, message: String, throwable: Throwable? = null) = log(LogLevel.ASSERT, tag, message, throwable)
    
    /**
     * Flush and close log file
     * Should be called on application shutdown
     */
    fun close() {
        lock.write {
            logWriter?.flush()
            logWriter?.close()
            logWriter = null
        }
    }
}
