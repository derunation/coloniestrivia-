package com.derunation.coloniestrivia.employment;

import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;

/**
 * Settings page for archery ranges and combat academies. The tab only appears once the colony has
 * completed the Socrates research; the server-side hiring gate uses the same research id.
 */
public final class TrainingSettingsModuleView extends SettingsModuleView {
    @Override
    public boolean isPageVisible() {
        return TrainingStudentHiring.isResearchGateOpen(this.getColony());
    }
}
