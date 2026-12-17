package org.jabref.gui.libraryproperties.saving;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ListProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;

import org.jabref.gui.commonfxcontrols.SortCriterionViewModel;
import org.jabref.gui.libraryproperties.PropertiesTabViewModel;
import org.jabref.logic.cleanup.FieldFormatterCleanup;
import org.jabref.logic.cleanup.FieldFormatterCleanupActions;
import org.jabref.logic.journals.AbbreviationType;
import org.jabref.logic.lint.JabFixConfiguration;
import org.jabref.model.entry.field.Field;
import org.jabref.model.entry.field.FieldFactory;
import org.jabref.model.entry.field.InternalField;
import org.jabref.model.entry.field.StandardField;
import org.jabref.model.metadata.LintSettings;
import org.jabref.model.metadata.MetaData;
import org.jabref.model.metadata.SaveOrder;

public class SavingPropertiesViewModel implements PropertiesTabViewModel {

    private static final SaveOrder UI_DEFAULT_SAVE_ORDER = new SaveOrder(SaveOrder.OrderType.ORIGINAL, List.of(
            new SaveOrder.SortCriterion(StandardField.AUTHOR),
            new SaveOrder.SortCriterion(StandardField.YEAR),
            new SaveOrder.SortCriterion(StandardField.TITLE),
            // Pro users generate their citation keys well. They can just delete the above three proposals and get a well-sorted library.
            new SaveOrder.SortCriterion(InternalField.KEY_FIELD)
    ));

    private final BooleanProperty protectDisableProperty = new SimpleBooleanProperty();
    private final BooleanProperty libraryProtectedProperty = new SimpleBooleanProperty();

    // SaveOrderConfigPanel
    private final BooleanProperty saveInOriginalProperty = new SimpleBooleanProperty();
    private final BooleanProperty saveInTableOrderProperty = new SimpleBooleanProperty();
    private final BooleanProperty saveInSpecifiedOrderProperty = new SimpleBooleanProperty();
    private final ListProperty<Field> sortableFieldsProperty = new SimpleListProperty<>(FXCollections.observableArrayList());
    private final ListProperty<SortCriterionViewModel> sortCriteriaProperty = new SimpleListProperty<>(FXCollections.observableArrayList(new ArrayList<>()));

    // FormattingRulesPanel
    private final BooleanProperty formattingEnabledProperty = new SimpleBooleanProperty();
    private final ObjectProperty<LintSettings> formattingProperty = new SimpleObjectProperty<>(LintSettings.NONE);

    // FieldFormatterCleanupsPanel
    private final BooleanProperty cleanupsDisableProperty = new SimpleBooleanProperty();
    private final ListProperty<FieldFormatterCleanup> cleanupsProperty = new SimpleListProperty<>(FXCollections.emptyObservableList());

    // Journal abbreviation on save
    private final ObjectProperty<AbbreviationType> journalAbbreviationOnSaveProperty = new SimpleObjectProperty<>();

    private final FieldFormatterCleanupActions defaultSaveActions;

    /// The order the dialog was opened with, which [#storeSettings] compares against so that
    /// leaving the controls alone writes nothing.
    private SaveOrder saveOrder = UI_DEFAULT_SAVE_ORDER;

    public SavingPropertiesViewModel(FieldFormatterCleanupActions defaultSaveActions) {
        this.defaultSaveActions = defaultSaveActions;
    }

    @Override
    public void setValues(MetaData metaData) {
        saveOrder = metaData.getSaveOrder().orElse(UI_DEFAULT_SAVE_ORDER);
        libraryProtectedProperty.setValue(metaData.isProtected());

        // SaveOrderConfigPanel, included via <?import ...> in FXML

        switch (saveOrder.getOrderType()) {
            case SPECIFIED ->
                    saveInSpecifiedOrderProperty.setValue(true);
            case ORIGINAL ->
                    saveInOriginalProperty.setValue(true);
            case TABLE ->
                    saveInTableOrderProperty.setValue(true);
        }

        sortableFieldsProperty.clear();

        Set<Field> fields = FieldFactory.getAllFieldsWithOutInternal();
        fields.add(InternalField.INTERNAL_ALL_FIELD);
        fields.add(InternalField.INTERNAL_ALL_TEXT_FIELDS_FIELD);
        fields.add(InternalField.KEY_FIELD);
        fields.add(InternalField.TYPE_HEADER);

        sortableFieldsProperty.addAll(FieldFactory.getStandardFieldsWithCitationKey());
        sortCriteriaProperty.clear();
        sortCriteriaProperty.addAll(saveOrder.getSortCriteria().stream()
                                             .map(SortCriterionViewModel::new)
                                             .toList());

        // FieldFormatterCleanupsPanel, included via <?import ...> in FXML

        Optional<FieldFormatterCleanupActions> saveActions = metaData.getSaveActions();
        saveActions.ifPresentOrElse(value -> {
            cleanupsDisableProperty.setValue(!value.isEnabled());
            cleanupsProperty.setValue(FXCollections.observableArrayList(value.getConfiguredActions()));
        }, () -> {
            cleanupsDisableProperty.setValue(!defaultSaveActions.isEnabled());
            cleanupsProperty.setValue(FXCollections.observableArrayList(defaultSaveActions.getConfiguredActions()));
        });

        // FormattingRulesPanel, included via <?import ...> in FXML

        metaData.getFormatting().ifPresentOrElse(formatting -> {
            formattingEnabledProperty.setValue(true);
            // Save Actions an older JabRef wrote beside the configuration apply beneath it, so they
            // are shown among its rules, where they move when the dialog is stored.
            formattingProperty.setValue(saveActions.map(item -> JabFixConfiguration.withSaveActions(item, formatting))
                                                   .orElse(formatting));
            cleanupsDisableProperty.setValue(true);
            cleanupsProperty.setValue(FXCollections.observableArrayList());
        }, () -> {
            formattingEnabledProperty.setValue(false);
            formattingProperty.setValue(metaData.getDisabledFormatting().orElse(LintSettings.NONE));
        });

        journalAbbreviationOnSaveProperty.setValue(metaData.getLibraryAbbreviationType().orElse(null));
    }

    @Override
    public void storeSettings(MetaData metaData) {
        if (libraryProtectedProperty.getValue()) {
            metaData.markAsProtected();
        } else {
            metaData.markAsNotProtected();
        }

        FieldFormatterCleanupActions fieldFormatterCleanupActions = new FieldFormatterCleanupActions(
                !cleanupsDisableProperty().getValue(),
                cleanupsProperty());

        if (FieldFormatterCleanupActions.DEFAULT_SAVE_ACTIONS.equals(fieldFormatterCleanupActions.getConfiguredActions())) {
            metaData.clearSaveActions();
        } else {
            // if all actions have been removed, remove the save actions from the MetaData
            if (fieldFormatterCleanupActions.getConfiguredActions().isEmpty()) {
                metaData.clearSaveActions();
            } else {
                metaData.setSaveActions(fieldFormatterCleanupActions);
            }
        }

        if (formattingEnabledProperty.getValue()) {
            // A configuration switched off beside the one that is on was not shown, so it stays.
            if (metaData.getFormatting().isEmpty()) {
                metaData.clearDisabledFormatting();
            }
            metaData.setFormatting(formattingProperty.getValue());
            // Moved into the configuration, see switchFormatting
            metaData.clearSaveActions();
        } else {
            metaData.clearFormatting();
            if (formattingProperty.getValue().isEmpty()) {
                metaData.clearDisabledFormatting();
            } else {
                metaData.setDisabledFormatting(formattingProperty.getValue());
            }
        }

        SaveOrder newSaveOrder = new SaveOrder(
                SaveOrder.OrderType.fromBooleans(saveInSpecifiedOrderProperty.getValue(), saveInOriginalProperty.getValue()),
                sortCriteriaProperty.stream().map(SortCriterionViewModel::getCriterion).toList());

        if (!newSaveOrder.equals(saveOrder)) {
            if (newSaveOrder.equals(SaveOrder.getDefaultSaveOrder())) {
                metaData.clearSaveOrder();
            } else {
                metaData.setSaveOrder(newSaveOrder);
            }
        }

        AbbreviationType abbreviationType = journalAbbreviationOnSaveProperty.getValue();
        if (abbreviationType != null) {
            metaData.setLibraryAbbreviationType(abbreviationType);
        } else {
            metaData.clearLibraryAbbreviationType();
        }
    }

    public BooleanProperty protectDisableProperty() {
        return protectDisableProperty;
    }

    public BooleanProperty libraryProtectedProperty() {
        return libraryProtectedProperty;
    }

    // SaveOrderConfigPanel

    public BooleanProperty saveInOriginalProperty() {
        return saveInOriginalProperty;
    }

    public BooleanProperty saveInTableOrderProperty() {
        return saveInTableOrderProperty;
    }

    public BooleanProperty saveInSpecifiedOrderProperty() {
        return saveInSpecifiedOrderProperty;
    }

    public ListProperty<Field> sortableFieldsProperty() {
        return sortableFieldsProperty;
    }

    public ListProperty<SortCriterionViewModel> sortCriteriaProperty() {
        return sortCriteriaProperty;
    }

    // FormattingRulesPanel

    // [impl->feat~jabgui.libraryproperties.formatting-rules~1]
    // [impl->req~jabgui.libraryproperties.formatting-rules-kept-when-disabled~1]
    /// Moves the Save Actions into the formatting rules when these are switched on, and the rules
    /// that are Save Actions back out when they are switched off, so that the dialog shows what the
    /// library will do. What else the rules say is kept while they are off, for switching them on
    /// again.
    public void switchFormatting() {
        LintSettings formatting = formattingProperty.getValue();
        if (formattingEnabledProperty.getValue()) {
            FieldFormatterCleanupActions saveActions = new FieldFormatterCleanupActions(!cleanupsDisableProperty.getValue(), List.copyOf(cleanupsProperty));
            formattingProperty.setValue(JabFixConfiguration.withSaveActions(saveActions, formatting));
            cleanupsDisableProperty.setValue(true);
            cleanupsProperty.setValue(FXCollections.observableArrayList());
        } else {
            List<FieldFormatterCleanup> movedBack = JabFixConfiguration.saveActionsIn(formatting);
            formattingProperty.setValue(JabFixConfiguration.withoutSaveActions(formatting));
            cleanupsDisableProperty.setValue(movedBack.isEmpty());
            cleanupsProperty.setValue(FXCollections.observableArrayList(movedBack));
        }
    }

    public BooleanProperty formattingEnabledProperty() {
        return formattingEnabledProperty;
    }

    public ObjectProperty<LintSettings> formattingProperty() {
        return formattingProperty;
    }

    // FieldFormatterCleanupsPanel

    public BooleanProperty cleanupsDisableProperty() {
        return cleanupsDisableProperty;
    }

    public ListProperty<FieldFormatterCleanup> cleanupsProperty() {
        return cleanupsProperty;
    }

    public ObjectProperty<AbbreviationType> journalAbbreviationOnSaveProperty() {
        return journalAbbreviationOnSaveProperty;
    }
}
