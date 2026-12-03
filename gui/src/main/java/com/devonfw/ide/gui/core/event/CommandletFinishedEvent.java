package com.devonfw.ide.gui.core.event;

/**
 * Event sent via the {@link GuiEventBus} when a commandlet started via the {@link com.devonfw.ide.gui.core.service.CommandletService} has finished. It is sent
 * on the background thread of the commandlet, so a listener touching the UI has to switch to the JavaFX thread itself.
 *
 * @param commandlet the name of the commandlet (e.g. "upgrade").
 * @param success {@code true} if the commandlet completed successfully, {@code false} if it failed.
 */
public record CommandletFinishedEvent(String commandlet, boolean success) {

}
