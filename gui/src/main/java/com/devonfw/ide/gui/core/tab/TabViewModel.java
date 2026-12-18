package com.devonfw.ide.gui.core.tab;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;

import com.devonfw.ide.gui.core.context.GuiStateManager;

/**
 * Base for the view models of all tabs.
 */
public abstract class TabViewModel {

  protected final GuiStateManager guiStateManager;

  private final BooleanProperty modified = new SimpleBooleanProperty(false);

  protected TabViewModel(GuiStateManager guiStateManager) {
    this.guiStateManager = guiStateManager;
  }

  /**
   * Sets whether this tab contains unsaved changes.
   *
   * @param modified {@code true} if the tab contains unsaved changes.
   */
  public void setModified(boolean modified) {
    this.modified.set(modified);
  }

  /**
   * @return {@code true} if this tab contains unsaved changes.
   */
  public boolean isModified() {
    return this.modified.get();
  }

  /**
   * @return the property that indicates whether this tab contains unsaved changes.
   */
  public BooleanProperty modifiedProperty() {
    return this.modified;
  }

  /**
   * @return the localization key used as the title of this tab.
   */
  public abstract String getTabTitleKey();

}
