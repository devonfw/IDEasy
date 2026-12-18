package com.devonfw.ide.gui.core.tab;

import javafx.beans.binding.Bindings;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Tab;

import com.devonfw.ide.gui.core.context.GuiStateManager;
import com.devonfw.ide.gui.core.event.TabChangeEvent;
import com.devonfw.ide.gui.core.modal.IdeDialog;
import com.devonfw.ide.gui.core.service.CommandletService;
import com.devonfw.ide.gui.core.service.NlsService;

/**
 * Base class for the tabs of the main window. Each tab combines a {@link TabViewModel} with a {@link TabView} that renders it.
 */
public abstract class TabComponent<T extends TabViewModel> {

  protected final GuiStateManager guiStateManager;
  protected final CommandletService commandletService;
  protected final NlsService nlsService;

  protected Tab tab;
  protected TabView view;
  protected T viewModel;

  /**
   * Creates the tab.
   *
   * @param guiStateManager the app-wide selection and context holder.
   */
  public TabComponent(GuiStateManager guiStateManager) {
    this.commandletService = guiStateManager.getCommandletService();
    this.nlsService = guiStateManager.getNlsService();
    this.guiStateManager = guiStateManager;
  }

  /**
   * Creates the tab's view and its view model.
   *
   * @return the created view.
   */
  public abstract TabView createTab();

  public abstract TabChangeEvent createTabChangeEvent();

  /**
   * @return the localization key used as the title (and identity) of this tab.
   */
  public abstract String getTabTitleKey();

  /**
   * @return the view
   */
  public abstract TabView getView();

  /**
   * @return the view model
   */
  public abstract T getViewModel();

  /**
   * Wires the common modified-state indicator and close confirmation to the given tab.
   *
   * @param tab the tab to configure.
   * @param tabViewModel the view model that reports the tab's modified state.
   */
  protected void configureTab(Tab tab, TabViewModel tabViewModel) {

    String title = this.nlsService.get(tabViewModel.getTabTitleKey());
    tab.textProperty().bind(Bindings.createStringBinding(
        () -> title + (tabViewModel.isModified() ? " *" : ""), tabViewModel.modifiedProperty()));
    tab.setOnCloseRequest(event -> {
      if (tabViewModel.isModified() && !confirmDiscardChanges()) {
        event.consume();
      }
    });
  }

  private boolean confirmDiscardChanges() {

    ButtonType discardButton = new ButtonType(this.nlsService.get("tab.close.discard"), ButtonData.OK_DONE);
    ButtonType cancelButton = new ButtonType(this.nlsService.get("tab.close.cancel"), ButtonData.CANCEL_CLOSE);
    IdeDialog dialog = new IdeDialog(AlertType.CONFIRMATION, this.nlsService.get("tab.close.confirm.message"), discardButton, cancelButton);
    dialog.setTitle(this.nlsService.get("tab.close.confirm.title"));
    dialog.setHeaderText(null);
    return dialog.showAndWait().filter(discardButton::equals).isPresent();
  }
}
