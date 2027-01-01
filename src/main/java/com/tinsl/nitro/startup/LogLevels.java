package com.tinsl.nitro.startup;

import com.tinsl.nitro.Nitro;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.AppenderRef;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.filter.CompositeFilter;
import org.apache.logging.log4j.core.filter.ThresholdFilter;

/**
 * The mod loader writes two trace messages for each mod, each priority and each creative tab, over a million
 * in a large pack. No log keeps them, but they carry a marker that NeoForge's log settings always accept, so
 * each one is put together in full before the last step throws it away. This turns away at the door what no
 * log would keep.
 */
public final class LogLevels {
    private LogLevels() {}

    public static void trim() {
        try {
            if (!(LogManager.getContext(false) instanceof LoggerContext context)) {
                return;
            }
            Configuration logs = context.getConfiguration();
            Level kept = mostDetailed(logs);
            if (kept.intLevel() >= Level.TRACE.intLevel()) {
                return;
            }
            Filter door = ThresholdFilter.createFilter(kept, Filter.Result.NEUTRAL, Filter.Result.DENY);
            Filter present = logs.getFilter();
            if (present == null) {
                logs.addFilter(door);
            } else {
                logs.removeFilter(present);
                logs.addFilter(CompositeFilter.createFilters(new Filter[] {door, present}));
            }
            context.updateLoggers();
            Nitro.LOGGER.debug("Nitro: no log keeps more than {}, so nothing below that is put together any more", kept);
        } catch (RuntimeException | LinkageError e) {
            Nitro.LOGGER.debug("Nitro: could not look at the log settings", e);
        }
    }

    private static Level mostDetailed(Configuration logs) {
        Level detailed = Level.OFF;
        for (LoggerConfig logger : logs.getLoggers().values()) {
            for (AppenderRef log : logger.getAppenderRefs()) {
                Level level = log.getLevel() == null ? Level.ALL : log.getLevel();
                if (level.intLevel() > detailed.intLevel()) {
                    detailed = level;
                }
            }
        }
        return detailed;
    }
}
