package org.apache.logging.log4j;

/** Ours: the part of log4j that this version of the game and its libraries call. The real one doesn't run in a browser. */
public interface Logger {
	void debug(String text);
	void debug(Object text);
	void debug(Object text, Throwable t);
	void debug(String text, Throwable t);
	void debug(org.apache.logging.log4j.util.Supplier<?> text);
	void debug(String text, Object... args);

	void debug(String text, org.apache.logging.log4j.util.Supplier<?>... args);
	void debug(String text, Object a0);
	void debug(String text, Object a0, Object a1);
	void debug(String text, Object a0, Object a1, Object a2);
	void debug(String text, Object a0, Object a1, Object a2, Object a3);
	void debug(String text, Object a0, Object a1, Object a2, Object a3, Object a4);
	void debug(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5);
	void debug(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6);
	void debug(Marker marker, String text);
	void debug(Marker marker, String text, Throwable t);
	void debug(Marker marker, String text, Object... args);
	void debug(Marker marker, String text, Object a0);
	void debug(Marker marker, String text, Object a0, Object a1);
	void debug(Marker marker, String text, Object a0, Object a1, Object a2);
	void info(String text);
	void info(Object text);
	void info(Object text, Throwable t);
	void info(String text, Throwable t);
	void info(org.apache.logging.log4j.util.Supplier<?> text);
	void info(String text, Object... args);

	void info(String text, org.apache.logging.log4j.util.Supplier<?>... args);
	void info(String text, Object a0);
	void info(String text, Object a0, Object a1);
	void info(String text, Object a0, Object a1, Object a2);
	void info(String text, Object a0, Object a1, Object a2, Object a3);
	void info(String text, Object a0, Object a1, Object a2, Object a3, Object a4);
	void info(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5);
	void info(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6);
	void info(Marker marker, String text);
	void info(Marker marker, String text, Throwable t);
	void info(Marker marker, String text, Object... args);
	void info(Marker marker, String text, Object a0);
	void info(Marker marker, String text, Object a0, Object a1);
	void info(Marker marker, String text, Object a0, Object a1, Object a2);
	void warn(String text);
	void warn(Object text);
	void warn(Object text, Throwable t);
	void warn(String text, Throwable t);
	void warn(org.apache.logging.log4j.util.Supplier<?> text);
	void warn(String text, Object... args);

	void warn(String text, org.apache.logging.log4j.util.Supplier<?>... args);
	void warn(String text, Object a0);
	void warn(String text, Object a0, Object a1);
	void warn(String text, Object a0, Object a1, Object a2);
	void warn(String text, Object a0, Object a1, Object a2, Object a3);
	void warn(String text, Object a0, Object a1, Object a2, Object a3, Object a4);
	void warn(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5);
	void warn(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6);
	void warn(Marker marker, String text);
	void warn(Marker marker, String text, Throwable t);
	void warn(Marker marker, String text, Object... args);
	void warn(Marker marker, String text, Object a0);
	void warn(Marker marker, String text, Object a0, Object a1);
	void warn(Marker marker, String text, Object a0, Object a1, Object a2);
	void error(String text);
	void error(Object text);
	void error(Object text, Throwable t);
	void error(String text, Throwable t);
	void error(org.apache.logging.log4j.util.Supplier<?> text);
	void error(String text, Object... args);

	void error(String text, org.apache.logging.log4j.util.Supplier<?>... args);
	void error(String text, Object a0);
	void error(String text, Object a0, Object a1);
	void error(String text, Object a0, Object a1, Object a2);
	void error(String text, Object a0, Object a1, Object a2, Object a3);
	void error(String text, Object a0, Object a1, Object a2, Object a3, Object a4);
	void error(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5);
	void error(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6);
	void error(Marker marker, String text);
	void error(Marker marker, String text, Throwable t);
	void error(Marker marker, String text, Object... args);
	void error(Marker marker, String text, Object a0);
	void error(Marker marker, String text, Object a0, Object a1);
	void error(Marker marker, String text, Object a0, Object a1, Object a2);
	void fatal(String text);
	void fatal(Object text);
	void fatal(Object text, Throwable t);
	void fatal(String text, Throwable t);
	void fatal(org.apache.logging.log4j.util.Supplier<?> text);
	void fatal(String text, Object... args);

	void fatal(String text, org.apache.logging.log4j.util.Supplier<?>... args);
	void fatal(String text, Object a0);
	void fatal(String text, Object a0, Object a1);
	void fatal(String text, Object a0, Object a1, Object a2);
	void fatal(String text, Object a0, Object a1, Object a2, Object a3);
	void fatal(String text, Object a0, Object a1, Object a2, Object a3, Object a4);
	void fatal(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5);
	void fatal(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6);
	void fatal(Marker marker, String text);
	void fatal(Marker marker, String text, Throwable t);
	void fatal(Marker marker, String text, Object... args);
	void fatal(Marker marker, String text, Object a0);
	void fatal(Marker marker, String text, Object a0, Object a1);
	void fatal(Marker marker, String text, Object a0, Object a1, Object a2);
	void trace(String text);
	void trace(Object text);
	void trace(Object text, Throwable t);
	void trace(String text, Throwable t);
	void trace(org.apache.logging.log4j.util.Supplier<?> text);
	void trace(String text, Object... args);

	void trace(String text, org.apache.logging.log4j.util.Supplier<?>... args);
	void trace(String text, Object a0);
	void trace(String text, Object a0, Object a1);
	void trace(String text, Object a0, Object a1, Object a2);
	void trace(String text, Object a0, Object a1, Object a2, Object a3);
	void trace(String text, Object a0, Object a1, Object a2, Object a3, Object a4);
	void trace(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5);
	void trace(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6);
	void trace(Marker marker, String text);
	void trace(Marker marker, String text, Throwable t);
	void trace(Marker marker, String text, Object... args);
	void trace(Marker marker, String text, Object a0);
	void trace(Marker marker, String text, Object a0, Object a1);
	void trace(Marker marker, String text, Object a0, Object a1, Object a2);
	boolean isDebugEnabled();

	boolean isInfoEnabled();

	boolean isWarnEnabled();

	boolean isTraceEnabled();

	boolean isErrorEnabled();

	String getName();
}
