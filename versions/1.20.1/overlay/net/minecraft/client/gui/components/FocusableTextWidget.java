package net.minecraft.client.gui.components;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** 1.20.2 and later have a class with this name. Here it is a line of text that wraps. */
public class FocusableTextWidget extends MultiLineTextWidget {
	public FocusableTextWidget(int maxWidth, Component text, Font font) {
		super(text, font);
		this.setMaxWidth(maxWidth);
		this.setCentered(true);
		this.active = false;
	}
}
