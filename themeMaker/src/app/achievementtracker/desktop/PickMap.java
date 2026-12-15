package app.achievementtracker.desktop;

/**
 * What to open in the Theme Maker when a part of the live preview is clicked. The preview names the part it found under the pointer (a "role");
 * this says which section holds its settings and which rows to flash there.
 */
final class PickMap {
    private PickMap() { }

    static final class Target {
        final String name, section;
        final String[] paths;
        Target(String name, String section, String... paths) { this.name = name; this.section = section; this.paths = paths; }
    }

    /** The settings behind a role, or null for a role that is not known. */
    static Target of(String role) {
        switch (role == null ? "" : role) {
            case "page": return new Target("Page", "colours", "colors.bg", "assets.background", "assets.backgroundMode");
            case "sidebar": return new Target("Side menu", "colours", "colors.side", "shape.sideFrame", "shape.sideGradient", "layout.sidebar", "layout.sidebarWidth", "assets.sidebar");
            case "nav": return new Target("Menu button", "shape", "shape.nav", "shape.navDividers", "colors.accent", "colors.selection", "colors.onSelection");
            case "radial": return new Target("Round menu", "layout", "layout.sidebar");
            case "card": return new Target("Card", "colours", "colors.card", "colors.line", "shape.radius", "shape.frame", "shape.borderWidth", "cards.opacity", "cards.frame");
            case "button": return new Target("Button", "colours", "colors.chip", "colors.onChip", "colors.hover", "colors.buttonBorder", "shape.buttons", "shape.buttonFormat");
            case "bar": return new Target("Progress bar", "shape", "shape.bars", "colors.track", "colors.accent");
            case "field": return new Target("Text box", "colours", "colors.field", "colors.onField", "shape.fields", "font.caret");
            case "title": return new Target("Page title", "font", "font.family", "font.scale", "font.case", "colors.text");
            case "text": return new Target("Text", "colours", "colors.text", "colors.muted", "font.family", "font.scale");
            case "status": return new Target("Bottom bar", "shape", "shape.statusStyle", "layout.statusBar", "shape.taskbarGradient", "colors.taskbar");
            case "header": return new Target("Top bar", "layout", "layout.header", "layout.gap");
            case "titlebar": return new Target("Window title bar", "shape", "shape.header", "shape.titleGradient", "colors.onTitle", "shape.frameless");
            case "level": return new Target("Level card", "ring", "ring.style", "ring.thickness", "ring.size", "ring.fill", "ring.track");
            case "ring": return new Target("Level ring", "ring", "ring.style", "ring.thickness", "ring.size", "ring.glow", "ring.fill", "ring.track");
            case "scroll": return new Target("Scroll bar", "shape", "shape.scrollbars");
            case "tabs": return new Target("Page tabs", "colours", "colors.chip", "colors.accent", "shape.buttons");
            default: return null;
        }
    }

    static final String[] ROLES = {"page", "sidebar", "nav", "radial", "card", "button", "bar", "field", "title", "text", "status", "header", "titlebar", "level", "ring", "scroll", "tabs"};
}
