package org.jabref.gui.libraryproperties.saving;

import java.util.List;
import java.util.Optional;

import org.jabref.logic.cleanup.FieldFormatterCleanup;
import org.jabref.logic.cleanup.FieldFormatterCleanupActions;
import org.jabref.logic.formatter.casechanger.LowerCaseFormatter;
import org.jabref.model.entry.field.StandardField;
import org.jabref.model.metadata.LintSettings;
import org.jabref.model.metadata.MetaData;
import org.jabref.model.metadata.RuleMode;
import org.jabref.model.metadata.RuleSelector;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavingPropertiesViewModelTest {

    private static final FieldFormatterCleanup TITLE_LOWER_CASE = new FieldFormatterCleanup(StandardField.TITLE, new LowerCaseFormatter());
    private static final LintSettings WHITESPACE = LintSettings.of(RuleSelector.of("surrounding-whitespace"), RuleMode.FIX);

    private final SavingPropertiesViewModel viewModel = new SavingPropertiesViewModel(
            new FieldFormatterCleanupActions(false, FieldFormatterCleanupActions.DEFAULT_SAVE_ACTIONS));

    @Test
    void aLibraryWithoutFormattingRulesIsStoredUnchanged() {
        MetaData metaData = new MetaData();
        MetaData stored = MetaData.copyOf(metaData);

        viewModel.setValues(metaData);
        viewModel.storeSettings(stored);

        assertEquals(metaData, stored);
    }

    @Test
    void aLibraryWithFormattingRulesShowsThemInsteadOfSaveActions() {
        MetaData metaData = new MetaData();
        metaData.setFormatting(WHITESPACE);

        viewModel.setValues(metaData);

        assertTrue(viewModel.formattingEnabledProperty().get());
        assertEquals(WHITESPACE, viewModel.formattingProperty().get());
        assertEquals(List.of(), viewModel.cleanupsProperty());
    }

    // [utest->feat~jabgui.libraryproperties.formatting-rules~1]
    @Test
    void switchingOnMovesTheSaveActionsIntoTheRules() {
        MetaData metaData = new MetaData();
        metaData.setSaveActions(new FieldFormatterCleanupActions(true, List.of(TITLE_LOWER_CASE)));
        viewModel.setValues(metaData);

        viewModel.formattingEnabledProperty().set(true);
        viewModel.switchFormatting();
        viewModel.storeSettings(metaData);

        assertEquals(Optional.of(LintSettings.of(RuleSelector.on(StandardField.TITLE, "lower-case"), RuleMode.FIX)), metaData.getFormatting());
        assertEquals(Optional.empty(), metaData.getSaveActions());
    }

    // [utest->req~jabgui.libraryproperties.formatting-rules-kept-when-disabled~1]
    @Test
    void switchingOffHandsTheSaveActionsBackAndKeepsTheOtherRulesDisabled() {
        MetaData metaData = new MetaData();
        metaData.setFormatting(WHITESPACE.and(RuleSelector.on(StandardField.TITLE, "lower-case"), RuleMode.FIX));
        viewModel.setValues(metaData);

        viewModel.formattingEnabledProperty().set(false);
        viewModel.switchFormatting();
        viewModel.storeSettings(metaData);

        assertEquals(Optional.empty(), metaData.getFormatting());
        assertEquals(Optional.of(WHITESPACE), metaData.getDisabledFormatting());
        assertEquals(Optional.of(new FieldFormatterCleanupActions(true, List.of(TITLE_LOWER_CASE))), metaData.getSaveActions());
    }

    // [utest->req~jabgui.libraryproperties.formatting-rules-kept-when-disabled~1]
    @Test
    void switchingOnAgainRestoresTheDisabledRules() {
        MetaData metaData = new MetaData();
        metaData.setDisabledFormatting(WHITESPACE);
        viewModel.setValues(metaData);

        assertFalse(viewModel.formattingEnabledProperty().get());
        assertEquals(WHITESPACE, viewModel.formattingProperty().get());

        viewModel.formattingEnabledProperty().set(true);
        viewModel.switchFormatting();
        viewModel.storeSettings(metaData);

        assertEquals(Optional.of(WHITESPACE), metaData.getFormatting());
        assertEquals(Optional.empty(), metaData.getDisabledFormatting());
    }

    /// The dialog shows only the rules that are on, so disabled ones beside them are not its to drop.
    @Test
    void disabledRulesBesideEnabledOnesAreKept() {
        LintSettings disabled = LintSettings.of(RuleSelector.of("repeated-whitespace"), RuleMode.CHECK);
        MetaData metaData = new MetaData();
        metaData.setFormatting(WHITESPACE);
        metaData.setDisabledFormatting(disabled);

        viewModel.setValues(metaData);
        viewModel.storeSettings(metaData);

        assertEquals(Optional.of(WHITESPACE), metaData.getFormatting());
        assertEquals(Optional.of(disabled), metaData.getDisabledFormatting());
    }

    /// An older JabRef may have written them beside the rules; they apply beneath them, which is
    /// where storing moves them.
    @Test
    void saveActionsBesideFormattingRulesMoveIntoThem() {
        MetaData metaData = new MetaData();
        metaData.setFormatting(WHITESPACE);
        metaData.setSaveActions(new FieldFormatterCleanupActions(true, List.of(TITLE_LOWER_CASE)));

        viewModel.setValues(metaData);
        viewModel.storeSettings(metaData);

        assertEquals(Optional.of(LintSettings.of(RuleSelector.on(StandardField.TITLE, "lower-case"), RuleMode.FIX)
                                             .and(RuleSelector.of("surrounding-whitespace"), RuleMode.FIX)),
                metaData.getFormatting());
        assertEquals(Optional.empty(), metaData.getSaveActions());
    }
}
