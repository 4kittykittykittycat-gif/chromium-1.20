package org.apache.logging.log4j;

/** Ours, see Logger. Hands everything to the logger that newer versions use. */
public final class LogManager {
	private static final Logger ALL = new Forward(org.slf4j.LoggerFactory.getLogger("Minecraft"));

	private LogManager() {
	}

	public static Logger getLogger() {
		return ALL;
	}

	public static Logger getLogger(String name) {
		return new Forward(org.slf4j.LoggerFactory.getLogger(name));
	}

	public static Logger getLogger(Class<?> c) {
		return getLogger(c.getName());
	}

	public static Object getContext() {
		return ALL;
	}

	public static void shutdown() {
	}

	private static final class Forward implements Logger {
		private final org.slf4j.Logger to;

		private static Object[] values(org.apache.logging.log4j.util.Supplier<?>[] args) {
			Object[] v = new Object[args.length];

			for (int i = 0; i < v.length; i++) {
				v[i] = args[i].get();
			}

			return v;
		}

		Forward(org.slf4j.Logger to) {
			this.to = to;
		}

		@Override
		public void debug(String text) {
			this.to.debug(text);
		}

		@Override
		public void debug(Object text) {
			this.to.debug(String.valueOf(text));
		}

		@Override
		public void debug(Object text, Throwable t) {
			this.to.debug(String.valueOf(text), t);
		}

		@Override
		public void debug(String text, Throwable t) {
			this.to.debug(text, t);
		}

		@Override
		public void debug(org.apache.logging.log4j.util.Supplier<?> text) {
			this.to.debug(String.valueOf(text.get()));
		}

		@Override
		public void debug(String text, org.apache.logging.log4j.util.Supplier<?>... args) {
			this.to.debug(text, values(args));
		}

		@Override
		public void debug(String text, Object... args) {
			this.to.debug(text, args);
		}

		@Override
		public void debug(String text, Object a0) {
			this.to.debug(text, new Object[]{a0});
		}

		@Override
		public void debug(String text, Object a0, Object a1) {
			this.to.debug(text, new Object[]{a0, a1});
		}

		@Override
		public void debug(String text, Object a0, Object a1, Object a2) {
			this.to.debug(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void debug(String text, Object a0, Object a1, Object a2, Object a3) {
			this.to.debug(text, new Object[]{a0, a1, a2, a3});
		}

		@Override
		public void debug(String text, Object a0, Object a1, Object a2, Object a3, Object a4) {
			this.to.debug(text, new Object[]{a0, a1, a2, a3, a4});
		}

		@Override
		public void debug(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5) {
			this.to.debug(text, new Object[]{a0, a1, a2, a3, a4, a5});
		}

		@Override
		public void debug(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6) {
			this.to.debug(text, new Object[]{a0, a1, a2, a3, a4, a5, a6});
		}

		@Override
		public void debug(Marker marker, String text) {
			this.to.debug(text);
		}

		@Override
		public void debug(Marker marker, String text, Throwable t) {
			this.to.debug(text, t);
		}

		@Override
		public void debug(Marker marker, String text, Object... args) {
			this.to.debug(text, args);
		}

		@Override
		public void debug(Marker marker, String text, Object a0) {
			this.to.debug(text, new Object[]{a0});
		}

		@Override
		public void debug(Marker marker, String text, Object a0, Object a1) {
			this.to.debug(text, new Object[]{a0, a1});
		}

		@Override
		public void debug(Marker marker, String text, Object a0, Object a1, Object a2) {
			this.to.debug(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void info(String text) {
			this.to.info(text);
		}

		@Override
		public void info(Object text) {
			this.to.info(String.valueOf(text));
		}

		@Override
		public void info(Object text, Throwable t) {
			this.to.info(String.valueOf(text), t);
		}

		@Override
		public void info(String text, Throwable t) {
			this.to.info(text, t);
		}

		@Override
		public void info(org.apache.logging.log4j.util.Supplier<?> text) {
			this.to.info(String.valueOf(text.get()));
		}

		@Override
		public void info(String text, org.apache.logging.log4j.util.Supplier<?>... args) {
			this.to.info(text, values(args));
		}

		@Override
		public void info(String text, Object... args) {
			this.to.info(text, args);
		}

		@Override
		public void info(String text, Object a0) {
			this.to.info(text, new Object[]{a0});
		}

		@Override
		public void info(String text, Object a0, Object a1) {
			this.to.info(text, new Object[]{a0, a1});
		}

		@Override
		public void info(String text, Object a0, Object a1, Object a2) {
			this.to.info(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void info(String text, Object a0, Object a1, Object a2, Object a3) {
			this.to.info(text, new Object[]{a0, a1, a2, a3});
		}

		@Override
		public void info(String text, Object a0, Object a1, Object a2, Object a3, Object a4) {
			this.to.info(text, new Object[]{a0, a1, a2, a3, a4});
		}

		@Override
		public void info(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5) {
			this.to.info(text, new Object[]{a0, a1, a2, a3, a4, a5});
		}

		@Override
		public void info(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6) {
			this.to.info(text, new Object[]{a0, a1, a2, a3, a4, a5, a6});
		}

		@Override
		public void info(Marker marker, String text) {
			this.to.info(text);
		}

		@Override
		public void info(Marker marker, String text, Throwable t) {
			this.to.info(text, t);
		}

		@Override
		public void info(Marker marker, String text, Object... args) {
			this.to.info(text, args);
		}

		@Override
		public void info(Marker marker, String text, Object a0) {
			this.to.info(text, new Object[]{a0});
		}

		@Override
		public void info(Marker marker, String text, Object a0, Object a1) {
			this.to.info(text, new Object[]{a0, a1});
		}

		@Override
		public void info(Marker marker, String text, Object a0, Object a1, Object a2) {
			this.to.info(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void warn(String text) {
			this.to.warn(text);
		}

		@Override
		public void warn(Object text) {
			this.to.warn(String.valueOf(text));
		}

		@Override
		public void warn(Object text, Throwable t) {
			this.to.warn(String.valueOf(text), t);
		}

		@Override
		public void warn(String text, Throwable t) {
			this.to.warn(text, t);
		}

		@Override
		public void warn(org.apache.logging.log4j.util.Supplier<?> text) {
			this.to.warn(String.valueOf(text.get()));
		}

		@Override
		public void warn(String text, org.apache.logging.log4j.util.Supplier<?>... args) {
			this.to.warn(text, values(args));
		}

		@Override
		public void warn(String text, Object... args) {
			this.to.warn(text, args);
		}

		@Override
		public void warn(String text, Object a0) {
			this.to.warn(text, new Object[]{a0});
		}

		@Override
		public void warn(String text, Object a0, Object a1) {
			this.to.warn(text, new Object[]{a0, a1});
		}

		@Override
		public void warn(String text, Object a0, Object a1, Object a2) {
			this.to.warn(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void warn(String text, Object a0, Object a1, Object a2, Object a3) {
			this.to.warn(text, new Object[]{a0, a1, a2, a3});
		}

		@Override
		public void warn(String text, Object a0, Object a1, Object a2, Object a3, Object a4) {
			this.to.warn(text, new Object[]{a0, a1, a2, a3, a4});
		}

		@Override
		public void warn(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5) {
			this.to.warn(text, new Object[]{a0, a1, a2, a3, a4, a5});
		}

		@Override
		public void warn(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6) {
			this.to.warn(text, new Object[]{a0, a1, a2, a3, a4, a5, a6});
		}

		@Override
		public void warn(Marker marker, String text) {
			this.to.warn(text);
		}

		@Override
		public void warn(Marker marker, String text, Throwable t) {
			this.to.warn(text, t);
		}

		@Override
		public void warn(Marker marker, String text, Object... args) {
			this.to.warn(text, args);
		}

		@Override
		public void warn(Marker marker, String text, Object a0) {
			this.to.warn(text, new Object[]{a0});
		}

		@Override
		public void warn(Marker marker, String text, Object a0, Object a1) {
			this.to.warn(text, new Object[]{a0, a1});
		}

		@Override
		public void warn(Marker marker, String text, Object a0, Object a1, Object a2) {
			this.to.warn(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void error(String text) {
			this.to.error(text);
		}

		@Override
		public void error(Object text) {
			this.to.error(String.valueOf(text));
		}

		@Override
		public void error(Object text, Throwable t) {
			this.to.error(String.valueOf(text), t);
		}

		@Override
		public void error(String text, Throwable t) {
			this.to.error(text, t);
		}

		@Override
		public void error(org.apache.logging.log4j.util.Supplier<?> text) {
			this.to.error(String.valueOf(text.get()));
		}

		@Override
		public void error(String text, org.apache.logging.log4j.util.Supplier<?>... args) {
			this.to.error(text, values(args));
		}

		@Override
		public void error(String text, Object... args) {
			this.to.error(text, args);
		}

		@Override
		public void error(String text, Object a0) {
			this.to.error(text, new Object[]{a0});
		}

		@Override
		public void error(String text, Object a0, Object a1) {
			this.to.error(text, new Object[]{a0, a1});
		}

		@Override
		public void error(String text, Object a0, Object a1, Object a2) {
			this.to.error(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void error(String text, Object a0, Object a1, Object a2, Object a3) {
			this.to.error(text, new Object[]{a0, a1, a2, a3});
		}

		@Override
		public void error(String text, Object a0, Object a1, Object a2, Object a3, Object a4) {
			this.to.error(text, new Object[]{a0, a1, a2, a3, a4});
		}

		@Override
		public void error(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5) {
			this.to.error(text, new Object[]{a0, a1, a2, a3, a4, a5});
		}

		@Override
		public void error(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6) {
			this.to.error(text, new Object[]{a0, a1, a2, a3, a4, a5, a6});
		}

		@Override
		public void error(Marker marker, String text) {
			this.to.error(text);
		}

		@Override
		public void error(Marker marker, String text, Throwable t) {
			this.to.error(text, t);
		}

		@Override
		public void error(Marker marker, String text, Object... args) {
			this.to.error(text, args);
		}

		@Override
		public void error(Marker marker, String text, Object a0) {
			this.to.error(text, new Object[]{a0});
		}

		@Override
		public void error(Marker marker, String text, Object a0, Object a1) {
			this.to.error(text, new Object[]{a0, a1});
		}

		@Override
		public void error(Marker marker, String text, Object a0, Object a1, Object a2) {
			this.to.error(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void fatal(String text) {
			this.to.error(text);
		}

		@Override
		public void fatal(Object text) {
			this.to.error(String.valueOf(text));
		}

		@Override
		public void fatal(Object text, Throwable t) {
			this.to.error(String.valueOf(text), t);
		}

		@Override
		public void fatal(String text, Throwable t) {
			this.to.error(text, t);
		}

		@Override
		public void fatal(org.apache.logging.log4j.util.Supplier<?> text) {
			this.to.error(String.valueOf(text.get()));
		}

		@Override
		public void fatal(String text, org.apache.logging.log4j.util.Supplier<?>... args) {
			this.to.error(text, values(args));
		}

		@Override
		public void fatal(String text, Object... args) {
			this.to.error(text, args);
		}

		@Override
		public void fatal(String text, Object a0) {
			this.to.error(text, new Object[]{a0});
		}

		@Override
		public void fatal(String text, Object a0, Object a1) {
			this.to.error(text, new Object[]{a0, a1});
		}

		@Override
		public void fatal(String text, Object a0, Object a1, Object a2) {
			this.to.error(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void fatal(String text, Object a0, Object a1, Object a2, Object a3) {
			this.to.error(text, new Object[]{a0, a1, a2, a3});
		}

		@Override
		public void fatal(String text, Object a0, Object a1, Object a2, Object a3, Object a4) {
			this.to.error(text, new Object[]{a0, a1, a2, a3, a4});
		}

		@Override
		public void fatal(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5) {
			this.to.error(text, new Object[]{a0, a1, a2, a3, a4, a5});
		}

		@Override
		public void fatal(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6) {
			this.to.error(text, new Object[]{a0, a1, a2, a3, a4, a5, a6});
		}

		@Override
		public void fatal(Marker marker, String text) {
			this.to.error(text);
		}

		@Override
		public void fatal(Marker marker, String text, Throwable t) {
			this.to.error(text, t);
		}

		@Override
		public void fatal(Marker marker, String text, Object... args) {
			this.to.error(text, args);
		}

		@Override
		public void fatal(Marker marker, String text, Object a0) {
			this.to.error(text, new Object[]{a0});
		}

		@Override
		public void fatal(Marker marker, String text, Object a0, Object a1) {
			this.to.error(text, new Object[]{a0, a1});
		}

		@Override
		public void fatal(Marker marker, String text, Object a0, Object a1, Object a2) {
			this.to.error(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void trace(String text) {
			this.to.trace(text);
		}

		@Override
		public void trace(Object text) {
			this.to.trace(String.valueOf(text));
		}

		@Override
		public void trace(Object text, Throwable t) {
			this.to.trace(String.valueOf(text), t);
		}

		@Override
		public void trace(String text, Throwable t) {
			this.to.trace(text, t);
		}

		@Override
		public void trace(org.apache.logging.log4j.util.Supplier<?> text) {
			this.to.trace(String.valueOf(text.get()));
		}

		@Override
		public void trace(String text, org.apache.logging.log4j.util.Supplier<?>... args) {
			this.to.trace(text, values(args));
		}

		@Override
		public void trace(String text, Object... args) {
			this.to.trace(text, args);
		}

		@Override
		public void trace(String text, Object a0) {
			this.to.trace(text, new Object[]{a0});
		}

		@Override
		public void trace(String text, Object a0, Object a1) {
			this.to.trace(text, new Object[]{a0, a1});
		}

		@Override
		public void trace(String text, Object a0, Object a1, Object a2) {
			this.to.trace(text, new Object[]{a0, a1, a2});
		}

		@Override
		public void trace(String text, Object a0, Object a1, Object a2, Object a3) {
			this.to.trace(text, new Object[]{a0, a1, a2, a3});
		}

		@Override
		public void trace(String text, Object a0, Object a1, Object a2, Object a3, Object a4) {
			this.to.trace(text, new Object[]{a0, a1, a2, a3, a4});
		}

		@Override
		public void trace(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5) {
			this.to.trace(text, new Object[]{a0, a1, a2, a3, a4, a5});
		}

		@Override
		public void trace(String text, Object a0, Object a1, Object a2, Object a3, Object a4, Object a5, Object a6) {
			this.to.trace(text, new Object[]{a0, a1, a2, a3, a4, a5, a6});
		}

		@Override
		public void trace(Marker marker, String text) {
			this.to.trace(text);
		}

		@Override
		public void trace(Marker marker, String text, Throwable t) {
			this.to.trace(text, t);
		}

		@Override
		public void trace(Marker marker, String text, Object... args) {
			this.to.trace(text, args);
		}

		@Override
		public void trace(Marker marker, String text, Object a0) {
			this.to.trace(text, new Object[]{a0});
		}

		@Override
		public void trace(Marker marker, String text, Object a0, Object a1) {
			this.to.trace(text, new Object[]{a0, a1});
		}

		@Override
		public void trace(Marker marker, String text, Object a0, Object a1, Object a2) {
			this.to.trace(text, new Object[]{a0, a1, a2});
		}

		@Override
		public boolean isDebugEnabled() {
			return this.to.isDebugEnabled();
		}

		@Override
		public boolean isInfoEnabled() {
			return this.to.isInfoEnabled();
		}

		@Override
		public boolean isWarnEnabled() {
			return this.to.isWarnEnabled();
		}

		@Override
		public boolean isTraceEnabled() {
			return this.to.isTraceEnabled();
		}

		@Override
		public boolean isErrorEnabled() {
			return this.to.isErrorEnabled();
		}

		@Override
		public String getName() {
			return this.to.getName();
		}
	}
}
