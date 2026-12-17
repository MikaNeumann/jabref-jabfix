package org.jabref.gui.libraryproperties.saving;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.ComboBoxTableCell;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import org.jabref.gui.icon.IconTheme;
import org.jabref.gui.util.FieldsUtil;
import org.jabref.gui.util.ValueTableCellFactory;
import org.jabref.gui.util.ViewModelListCellFactory;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.lint.JabFixMode;
import org.jabref.logic.lint.rule.Rule;
import org.jabref.logic.preferences.CliPreferences;
import org.jabref.model.entry.field.Field;
import org.jabref.model.entry.field.FieldTextMapper;
import org.jabref.model.entry.field.InternalField;
import org.jabref.model.metadata.LintSettings;
import org.jabref.model.metadata.RuleMode;
import org.jabref.model.metadata.RuleSelector;
import org.jabref.model.metadata.RuleSettings;

import com.airhacks.afterburner.views.ViewLoader;
import jakarta.inject.Inject;
import org.controlsfx.control.SearchableComboBox;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/// The mode and the rules of a library's formatting configuration, laid out like the Save Actions
/// in [org.jabref.gui.commonfxcontrols.FieldFormatterCleanupsPanel].
@NullMarked
public class FormattingRulesPanel extends VBox {

    private static final StringConverter<RuleMode> RULE_MODE_CONVERTER = new StringConverter<>() {
        @Override
        public String toString(RuleMode mode) {
            return FormattingRulesPanelViewModel.displayName(mode);
        }

        @Override
        public @Nullable RuleMode fromString(String string) {
            return null;
        }
    };

    @FXML private ComboBox<@Nullable JabFixMode> mode;
    @FXML private TableView<Map.Entry<RuleSelector, RuleSettings>> rulesList;
    @FXML private TableColumn<Map.Entry<RuleSelector, RuleSettings>, Field> fieldColumn;
    @FXML private TableColumn<Map.Entry<RuleSelector, RuleSettings>, Map.Entry<RuleSelector, RuleSettings>> ruleColumn;
    @FXML private TableColumn<Map.Entry<RuleSelector, RuleSettings>, RuleMode> ruleModeColumn;
    @FXML private TableColumn<Map.Entry<RuleSelector, RuleSettings>, RuleSelector> actionsColumn;
    @FXML private SearchableComboBox<Field> addableFields;
    @FXML private SearchableComboBox<Rule> addableRules;
    @FXML private ComboBox<RuleMode> addableRuleMode;

    @Inject private CliPreferences preferences;

    private FormattingRulesPanelViewModel viewModel;

    public FormattingRulesPanel() {
        ViewLoader.view(this)
                  .root(this)
                  .load();
    }

    @FXML
    private void initialize() {
        this.viewModel = new FormattingRulesPanelViewModel(preferences.getFieldPreferences());

        setupMode();
        setupTable();
        setupCombos();
    }

    private void setupMode() {
        List<@Nullable JabFixMode> modes = new ArrayList<>();
        modes.add(null);
        modes.addAll(List.of(JabFixMode.values()));
        mode.setItems(FXCollections.observableArrayList(modes));
        mode.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable JabFixMode jabFixMode) {
                return Optional.ofNullable(jabFixMode)
                               .map(JabFixMode::getKey)
                               .orElseGet(() -> Localization.lang("None"));
            }

            @Override
            public @Nullable JabFixMode fromString(String string) {
                return null;
            }
        });
        mode.valueProperty().bindBidirectional(viewModel.modeProperty());
    }

    private void setupTable() {
        rulesList.itemsProperty().bind(viewModel.rulesProperty());

        fieldColumn.setCellValueFactory(cellData -> new ReadOnlyObjectWrapper<>(cellData.getValue().getKey().field().orElse(InternalField.INTERNAL_ALL_FIELD)));
        new ValueTableCellFactory<Map.Entry<RuleSelector, RuleSettings>, Field>()
                .withText(FieldTextMapper::getDisplayName)
                .install(fieldColumn);

        ruleColumn.setCellValueFactory(cellData -> new ReadOnlyObjectWrapper<>(cellData.getValue()));
        new ValueTableCellFactory<Map.Entry<RuleSelector, RuleSettings>, Map.Entry<RuleSelector, RuleSettings>>()
                .withText(FormattingRulesPanel::ruleText)
                .withTooltip(entry -> viewModel.descriptionOf(entry.getKey().ruleId()).orElse(""))
                .install(ruleColumn);

        ruleModeColumn.setCellValueFactory(cellData -> new ReadOnlyObjectWrapper<>(cellData.getValue().getValue().mode()));
        ruleModeColumn.setCellFactory(ComboBoxTableCell.forTableColumn(RULE_MODE_CONVERTER, RuleMode.values()));
        ruleModeColumn.setOnEditCommit(event -> viewModel.changeRuleMode(event.getRowValue().getKey(), event.getNewValue()));

        actionsColumn.setCellValueFactory(cellData -> new ReadOnlyObjectWrapper<>(cellData.getValue().getKey()));
        new ValueTableCellFactory<Map.Entry<RuleSelector, RuleSettings>, RuleSelector>()
                .withGraphic(_ -> IconTheme.JabRefIcons.DELETE_ENTRY.getGraphicNode())
                .withTooltip(_ -> Localization.lang("Remove"))
                .withOnMouseClickedEvent(selector -> _ -> viewModel.removeRule(selector))
                .withContentAlignment(Pos.CENTER)
                .install(actionsColumn);

        rulesList.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DELETE) {
                Optional.ofNullable(rulesList.getSelectionModel().getSelectedItem())
                        .ifPresent(entry -> viewModel.removeRule(entry.getKey()));
            }
        });
    }

    /// The rule id, followed by the values the rule takes, which the panel shows but does not edit.
    private static String ruleText(Map.Entry<RuleSelector, RuleSettings> entry) {
        StringJoiner text = new StringJoiner(", ", entry.getKey().ruleId() + " (", ")")
                .setEmptyValue(entry.getKey().ruleId());
        entry.getValue().values().forEach((name, value) -> text.add(name + "=" + value));
        return text.toString();
    }

    private void setupCombos() {
        new ViewModelListCellFactory<Field>()
                .withText(FieldTextMapper::getDisplayName)
                .install(addableFields);
        addableFields.setConverter(FieldsUtil.FIELD_STRING_CONVERTER);
        addableFields.itemsProperty().bind(viewModel.availableFieldsProperty());
        addableFields.valueProperty().bindBidirectional(viewModel.selectedFieldProperty());

        new ViewModelListCellFactory<Rule>()
                .withText(Rule::id)
                .withStringTooltip(Rule::description)
                .install(addableRules);
        addableRules.setConverter(new StringConverter<>() {
            @Override
            public String toString(@Nullable Rule rule) {
                return Optional.ofNullable(rule).map(Rule::id).orElse("");
            }

            @Override
            public @Nullable Rule fromString(String string) {
                return null;
            }
        });
        addableRules.itemsProperty().bind(viewModel.availableRulesProperty());
        addableRules.valueProperty().bindBidirectional(viewModel.selectedRuleProperty());

        new ViewModelListCellFactory<RuleMode>()
                .withText(FormattingRulesPanelViewModel::displayName)
                .install(addableRuleMode);
        addableRuleMode.setItems(FXCollections.observableArrayList(RuleMode.values()));
        addableRuleMode.valueProperty().bindBidirectional(viewModel.selectedRuleModeProperty());
    }

    @FXML
    private void addRule() {
        viewModel.addRule();
    }

    public ObjectProperty<LintSettings> settingsProperty() {
        return viewModel.settingsProperty();
    }
}
