package org.jabref.gui.libraryproperties.saving;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jabref.logic.bibtex.FieldPreferences;
import org.jabref.logic.lint.JabFixMode;
import org.jabref.logic.lint.rule.Rule;
import org.jabref.model.entry.field.StandardField;
import org.jabref.model.metadata.LintSettings;
import org.jabref.model.metadata.RuleMode;
import org.jabref.model.metadata.RuleSelector;
import org.jabref.model.metadata.RuleSettings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FormattingRulesPanelViewModelTest {

    private final FormattingRulesPanelViewModel viewModel = new FormattingRulesPanelViewModel(new FieldPreferences(true, List.of(), List.of()));

    // [utest->feat~jabgui.libraryproperties.formatting-rules~1]
    @Test
    void aRuleAddedOnAllFieldsNamesNoField() {
        viewModel.selectedRuleProperty().set(rule("surrounding-whitespace"));
        viewModel.selectedRuleModeProperty().set(RuleMode.CHECK);

        viewModel.addRule();

        assertEquals(LintSettings.of(RuleSelector.of("surrounding-whitespace"), RuleMode.CHECK), viewModel.settingsProperty().get());
    }

    // [utest->feat~jabgui.libraryproperties.formatting-rules~1]
    @Test
    void aRuleAddedOnAFieldNamesIt() {
        viewModel.selectedFieldProperty().set(StandardField.TITLE);
        viewModel.selectedRuleProperty().set(rule("lower-case"));

        viewModel.addRule();

        assertEquals(LintSettings.of(RuleSelector.on(StandardField.TITLE, "lower-case"), RuleMode.FIX), viewModel.settingsProperty().get());
    }

    @Test
    void changingHowFarARuleGoesKeepsItsValues() {
        LinkedHashMap<String, String> inParentheses = new LinkedHashMap<>(Map.of("bracket", "parentheses"));
        viewModel.settingsProperty().set(LintSettings.NONE.and(RuleSelector.of("entry-brackets"), new RuleSettings(RuleMode.FIX, inParentheses)));

        viewModel.changeRuleMode(RuleSelector.of("entry-brackets"), RuleMode.CHECK);

        assertEquals(LintSettings.NONE.and(RuleSelector.of("entry-brackets"), new RuleSettings(RuleMode.CHECK, inParentheses)),
                viewModel.settingsProperty().get());
    }

    @Test
    void theTableShowsTheRulesInTheirOrder() {
        LintSettings settings = LintSettings.of(RuleSelector.of("surrounding-whitespace"), RuleMode.FIX)
                                            .and(RuleSelector.on(StandardField.TITLE, "lower-case"), RuleMode.CHECK);

        viewModel.settingsProperty().set(settings);

        assertEquals(List.copyOf(settings.rules().sequencedEntrySet()), viewModel.rulesProperty());
    }

    @Test
    void aRemovedRuleLeavesTheTable() {
        viewModel.settingsProperty().set(LintSettings.of(RuleSelector.of("surrounding-whitespace"), RuleMode.FIX));

        viewModel.removeRule(RuleSelector.of("surrounding-whitespace"));

        assertEquals(List.of(), viewModel.rulesProperty());
    }

    @Test
    void pickingAModeLaysTheRulesOverIt() {
        viewModel.modeProperty().set(JabFixMode.WHITESPACE);

        assertEquals(Optional.of(JabFixMode.WHITESPACE.getKey()), viewModel.settingsProperty().get().mode());
    }

    @Test
    void pickingNoModeRemovesIt() {
        viewModel.settingsProperty().set(LintSettings.NONE.withMode(JabFixMode.WHITESPACE.getKey()));

        viewModel.modeProperty().set(null);

        assertEquals(Optional.empty(), viewModel.settingsProperty().get().mode());
    }

    /// It may come from a newer JabFix, so it stays until another mode is picked.
    @Test
    void aModeThisJabFixDoesNotKnowShowsAsNoneAndIsKept() {
        viewModel.settingsProperty().set(LintSettings.NONE.withMode("mode-of-a-newer-jabfix"));

        assertNull(viewModel.modeProperty().get());
        assertEquals(Optional.of("mode-of-a-newer-jabfix"), viewModel.settingsProperty().get().mode());
    }

    private Rule rule(String id) {
        return viewModel.availableRulesProperty().stream()
                        .filter(rule -> rule.id().equals(id))
                        .findFirst()
                        .orElseThrow();
    }
}
