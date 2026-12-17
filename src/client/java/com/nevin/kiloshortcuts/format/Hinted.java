package com.nevin.kiloshortcuts.format;

import net.minecraft.network.chat.Component;

/** A widget that explains itself when hovered. */
interface Hinted {

	/** May be null. */
	Component hint();
}
