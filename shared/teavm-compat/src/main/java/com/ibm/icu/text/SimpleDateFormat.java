package com.ibm.icu.text;

import com.ibm.icu.util.ULocale;
import java.util.Calendar;
import java.util.Date;

/**
 * Dates of item models ("minecraft:local_time", since 1.21.4): chests look like presents from December 24 to 26. Always in the player's own time
 * zone and with numbers, names of days and months in English. Doesn't use java.text, which would bring all languages of Java along.
 */
public class SimpleDateFormat extends DateFormat {

	private static final String[] MONTHS = { "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December" };
	private static final String[] DAYS = { "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday" };

	private final String pattern;

	public SimpleDateFormat(String pattern, ULocale locale) {
		this.pattern = pattern;
	}

	public SimpleDateFormat(String pattern) {
		this.pattern = pattern;
	}

	@Override
	public String format(Date date) {
		Calendar c = Calendar.getInstance();
		c.setTime(date);
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < this.pattern.length();) {
			char ch = this.pattern.charAt(i);
			if (ch == '\'') {
				int end = this.pattern.indexOf('\'', i + 1);
				if (end == i + 1) {
					out.append('\'');
				} else {
					out.append(this.pattern, i + 1, end < 0 ? this.pattern.length() : end);
				}
				i = end < 0 ? this.pattern.length() : end + 1;
				continue;
			}
			int n = 1;
			while (i + n < this.pattern.length() && this.pattern.charAt(i + n) == ch) {
				++n;
			}
			i += n;
			switch (ch) {
				case 'y', 'u' -> number(out, n == 2 ? c.get(Calendar.YEAR) % 100 : c.get(Calendar.YEAR), n);
				case 'M', 'L' -> {
					if (n < 3) {
						number(out, c.get(Calendar.MONTH) + 1, n);
					} else {
						name(out, MONTHS[c.get(Calendar.MONTH)], n);
					}
				}
				case 'd' -> number(out, c.get(Calendar.DAY_OF_MONTH), n);
				case 'D' -> number(out, c.get(Calendar.DAY_OF_YEAR), n);
				case 'E' -> name(out, DAYS[c.get(Calendar.DAY_OF_WEEK) - 1], n);
				case 'a' -> out.append(c.get(Calendar.HOUR_OF_DAY) < 12 ? "AM" : "PM");
				case 'H' -> number(out, c.get(Calendar.HOUR_OF_DAY), n);
				case 'k' -> number(out, (c.get(Calendar.HOUR_OF_DAY) + 23) % 24 + 1, n);
				case 'K' -> number(out, c.get(Calendar.HOUR_OF_DAY) % 12, n);
				case 'h' -> number(out, (c.get(Calendar.HOUR_OF_DAY) + 11) % 12 + 1, n);
				case 'm' -> number(out, c.get(Calendar.MINUTE), n);
				case 's' -> number(out, c.get(Calendar.SECOND), n);
				case 'S' -> number(out, c.get(Calendar.MILLISECOND), n);
				default -> out.append(String.valueOf(ch).repeat(n));
			}
		}
		return out.toString();
	}

	private static void number(StringBuilder out, int value, int digits) {
		String s = Integer.toString(value);
		out.append("0".repeat(Math.max(0, digits - s.length()))).append(s);
	}

	private static void name(StringBuilder out, String name, int n) {
		out.append(n == 4 ? name : name.substring(0, 3));
	}
}
