package org.jabref.gui.libraryproperties.saving;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import javafx.beans.property.ListProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.SortedList;

import org.jabref.gui.util.BindingsHelper;
import org.jabref.logic.bibtex.FieldPreferences;
import org.jabref.logic.l10n.Localization;
import org.jabref.logic.lint.JabFixMode;
import org.jabref.logic.lint.rule.Rule;
import org.jabref.logic.lint.rule.RuleSet;
import org.jabref.model.entry.field.Field;
import org.jabref.model.entry.field.FieldFactory;
import org.jabref.model.entry.field.FieldTextMapper;
import org.jabref.model.entry.field.InternalField;
import org.jabref.model.metadata.LintSettings;
import org.jabref.model.metadata.RuleMode;
import org.jabref.model.metadata.RuleSelector;
import org.jabref.model.metadata.RuleSettings;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/// Edits the rules and the mode of a library's formatting configuration.
///
/// The [LintSettings] are the state, and every edit replaces them, so that what the panel cannot
/// show -- the values a rule takes, or what a newer JabFix wrote -- goes through untouched.
@NullMarked
public class FormattingRulesPanelViewModel {

    private final ObjectProperty<LintSettings> settingsProperty = new SimpleObjectProperty<>(LintSettings.NONE);
    private final ListProperty<Map.Entry<RuleSelector, RuleSettings>> rulesProperty = new SimpleListProperty<>(FXCollections.observableArrayList());
    private final ObjectProperty<@Nullable JabFixMode> modeProperty = new SimpleObjectProperty<>();

    private final ListProperty<Field> availableFieldsProperty = new SimpleListProperty<>(new SortedList<>(FXCollections.observableArrayList(FieldFactory.getCommonFields()), Comparator.comparing(FieldTextMapper::getDisplayName)));
    private final ObjectProperty<@Nullable Field> selectedFieldProperty = new SimpleObjectProperty<>(InternalField.INTERNAL_ALL_FIELD);
    private final ListProperty<Rule> availableRulesProperty;
    private final ObjectProperty<@Nullable Rule> selectedRuleProperty = new SimpleObjectProperty<>();
    private final ObjectProperty<RuleMode> selectedRuleModeProperty = new SimpleObjectProperty<>(RuleMode.FIX);

    private final Map<String, Rule> rulesById;

    public FormattingRulesPanelViewModel(FieldPreferences fieldPreferences) {
        rulesById = RuleSet.known(fieldPreferences).rules().stream()
                           .collect(Collectors.toMap(Rule::id, Function.identity(), (first, _) -> first, LinkedHashMap::new));
        availableRulesProperty = new SimpleListProperty<>(new SortedList<>(FXCollections.observableArrayList(rulesById.values()), Comparator.comparing(Rule::id)));

        settingsProperty.addListener((_, _, settings) -> rulesProperty.setAll(List.copyOf(settings.rules().sequencedEntrySet())));
        BindingsHelper.bindBidirectional(modeProperty, settingsProperty,
                (LintSettings settings) -> modeProperty.set(settings.mode().flatMap(JabFixMode::fromKey).orElse(null)),
                (@Nullable JabFixMode mode) -> setMode(mode));
    }

    /// A mode this JabFix does not know shows as none, and stays in the settings until another one
    /// is picked.
    private void setMode(@Nullable JabFixMode mode) {
        LintSettings settings = settingsProperty.get();
        settingsProperty.set(Optional.ofNullable(mode)
                                     .map(picked -> settings.withMode(picked.getKey()))
                                     .orElseGet(settings::withoutMode));
    }

    // [impl->feat~jabgui.libraryproperties.formatting-rules~1]
    /// Adds the selected rule on the selected field, or on every field where that is `all`. A rule
    /// that is already there takes the selected mode instead.
    public void addRule() {
        Optional.ofNullable(selectedRuleProperty.get()).ifPresent(rule -> {
            RuleSelector selector = Optional.ofNullable(selectedFieldProperty.get())
                                            .filter(field -> field != InternalField.INTERNAL_ALL_FIELD)
                                            .map(field -> RuleSelector.on(field, rule.id()))
                                            .orElseGet(() -> RuleSelector.of(rule.id()));
            changeRuleMode(selector, selectedRuleModeProperty.get());
        });
    }

    /// The selector keeps its place and the values it takes; only how far it goes changes.
    public void changeRuleMode(RuleSelector selector, RuleMode mode) {
        LintSettings settings = settingsProperty.get();
        SequencedMap<String, String> values = Optional.ofNullable(settings.rules().get(selector))
                                                      .map(RuleSettings::values)
                                                      .orElseGet(LinkedHashMap::new);
        settingsProperty.set(settings.and(selector, new RuleSettings(mode, values)));
    }

    public void removeRule(RuleSelector selector) {
        settingsProperty.set(settingsProperty.get().without(selector));
    }

    /// One sentence on what the rule does, or nothing for a rule this JabFix does not know.
    public Optional<String> descriptionOf(String ruleId) {
        return Optional.ofNullable(rulesById.get(ruleId)).map(Rule::description);
    }

    public static String displayName(RuleMode mode) {
        return switch (mode) {
            case OFF ->
                    Localization.lang("Off");
            case CHECK ->
                    Localization.lang("Check");
            case FIX ->
                    Localization.lang("Fix");
        };
    }

    public ObjectProperty<LintSettings> settingsProperty() {
        return settingsProperty;
    }

    public ListProperty<Map.Entry<RuleSelector, RuleSettings>> rulesProperty() {
        return rulesProperty;
    }

    public ObjectProperty<@Nullable JabFixMode> modeProperty() {
        return modeProperty;
    }

    public ListProperty<Field> availableFieldsProperty() {
        return availableFieldsProperty;
    }

    public ObjectProperty<@Nullable Field> selectedFieldProperty() {
        return selectedFieldProperty;
    }

    public ListProperty<Rule> availableRulesProperty() {
        return availableRulesProperty;
    }

    public ObjectProperty<@Nullable Rule> selectedRuleProperty() {
        return selectedRuleProperty;
    }

    public ObjectProperty<RuleMode> selectedRuleModeProperty() {
        return selectedRuleModeProperty;
    }
}
