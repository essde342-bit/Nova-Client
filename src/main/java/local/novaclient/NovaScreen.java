package local.novaclient;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class NovaScreen extends Screen {
    private static final int PANEL_WIDTH = 470;
    private static final int ROW_HEIGHT = 35;
    private static final int ROW_GAP = 5;
    private static final int HEADER_HEIGHT = 43;
    private static final int TABS_HEIGHT = 39;
    private static final int FOOTER_HEIGHT = 30;

    private static final String[] TABS = {"ALL", "COMBAT", "PLAYER", "VISUAL", "WORLD"};

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int scrollOffset;
    private int selectedTab;

    public NovaScreen() {
        super(Text.literal("Nova Client"));
    }

    @Override
    protected void init() {
        panelW = Math.min(PANEL_WIDTH, Math.max(300, width - 24));
        panelH = Math.min(520, Math.max(250, height - 24));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        scrollOffset = 0;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int right = panelX + panelW;
        int bottom = panelY + panelH;

        // Main panel and top accent.
        context.fill(panelX, panelY, right, bottom, 0xF20D1018);
        context.fill(panelX, panelY, panelX + 4, bottom, 0xFFE4487A);
        context.fill(panelX + 4, panelY, right, panelY + HEADER_HEIGHT, 0xFF171A24);

        context.drawText(textRenderer, "✦  NOVA CLIENT", panelX + 17, panelY + 10, 0xFFF5F5F8, false);
        context.drawText(textRenderer, "1.1.0  /  FABRIC 1.21.4", right - 153, panelY + 12, 0xFF9A9DAD, false);

        drawTabs(context, mouseX, mouseY);
        drawModules(context, mouseX, mouseY);
        drawFooter(context);

        super.render(context, mouseX, mouseY, delta);
    }

    private void drawTabs(DrawContext context, int mouseX, int mouseY) {
        int tabTop = panelY + HEADER_HEIGHT + 7;
        int tabHeight = 25;
        int innerLeft = panelX + 15;
        int availableWidth = panelW - 30;
        int tabWidth = availableWidth / TABS.length;

        for (int i = 0; i < TABS.length; i++) {
            int x = innerLeft + i * tabWidth;
            int width = i == TABS.length - 1 ? panelX + panelW - 15 - x : tabWidth - 4;
            boolean selected = selectedTab == i;
            boolean hovered = mouseX >= x && mouseX <= x + width
                    && mouseY >= tabTop && mouseY <= tabTop + tabHeight;

            int background = selected ? 0xFF3A2431 : hovered ? 0xFF292D39 : 0xFF20232D;
            int foreground = selected ? 0xFFFFB8D0 : 0xFFADB0BD;
            context.fill(x, tabTop, x + width, tabTop + tabHeight, background);
            drawCentered(context, TABS[i], x, tabTop + 8, width, foreground);
        }
    }

    private void drawModules(DrawContext context, int mouseX, int mouseY) {
        List<NovaClient.Feature> features = filteredFeatures();
        int contentTop = panelY + HEADER_HEIGHT + TABS_HEIGHT;
        int contentBottom = panelY + panelH - FOOTER_HEIGHT;
        int rowStep = ROW_HEIGHT + ROW_GAP;
        // Keep a small strip free for the scroll-position indicator.
        int visibleRows = Math.max(1, (contentBottom - contentTop - 22) / rowStep);
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, features.size() - visibleRows)));

        if (features.isEmpty()) {
            context.drawText(textRenderer, "No modules in this category", panelX + 20,
                    contentTop + 14, 0xFF9296A5, false);
            return;
        }

        int end = Math.min(features.size(), scrollOffset + visibleRows);
        for (int i = scrollOffset; i < end; i++) {
            NovaClient.Feature feature = features.get(i);
            int visibleIndex = i - scrollOffset;
            int y = contentTop + 5 + visibleIndex * rowStep;
            int rowLeft = panelX + 14;
            int rowRight = panelX + panelW - 14;
            boolean hovered = mouseX >= rowLeft && mouseX <= rowRight
                    && mouseY >= y && mouseY <= y + ROW_HEIGHT;

            int rowColor = hovered ? 0xFF292C38 : 0xFF20232D;
            context.fill(rowLeft, y, rowRight, y + ROW_HEIGHT, rowColor);
            context.fill(rowLeft, y, rowLeft + 2, y + ROW_HEIGHT,
                    feature.enabled ? 0xFFE4487A : 0xFF454957);

            int titleColor = feature.implemented
                    ? (feature.enabled ? 0xFFFFD8E5 : 0xFFF0F0F4)
                    : 0xFF9296A5;
            context.drawText(textRenderer, feature.title, rowLeft + 12, y + 6, titleColor, false);
            String description = textRenderer.trimToWidth(feature.description, panelW - 112);
            context.drawText(textRenderer, description, rowLeft + 12, y + 20,
                    0xFF9296A5, false);

            drawStatus(context, feature, rowRight - 59, y + 9);
        }

        if (features.size() > visibleRows) {
            String scrollText = (scrollOffset + 1) + "-" + end + " / " + features.size();
            context.drawText(textRenderer, scrollText, panelX + panelW - 74,
                    contentBottom - 11, 0xFF777C8C, false);
        }
    }

    private void drawStatus(DrawContext context, NovaClient.Feature feature, int x, int y) {
        int color;
        String label;
        if (!feature.implemented) {
            color = 0xFF343744;
            label = "SOON";
        } else if (feature.enabled) {
            color = 0xFF67344D;
            label = "ON";
        } else {
            color = 0xFF343744;
            label = "OFF";
        }
        context.fill(x, y, x + 47, y + 17, color);
        drawCentered(context, label, x, y + 5, 47,
                feature.enabled ? 0xFFFFC5D8 : 0xFFB8BBC6);
    }

    private void drawFooter(DrawContext context) {
        int y = panelY + panelH - FOOTER_HEIGHT + 8;
        int active = 0;
        for (NovaClient.Feature feature : NovaClient.Feature.values()) {
            if (feature.enabled) active++;
        }
        context.drawText(textRenderer, "RIGHT SHIFT  ·  CLOSE", panelX + 16, y, 0xFF858A99, false);
        String status = active + " ACTIVE MODULE" + (active == 1 ? "" : "S");
        context.drawText(textRenderer, status, panelX + panelW - 16 - textRenderer.getWidth(status), y,
                0xFFB7BAC5, false);
    }

    private List<NovaClient.Feature> filteredFeatures() {
        List<NovaClient.Feature> result = new ArrayList<>();
        for (NovaClient.Feature feature : NovaClient.Feature.values()) {
            if (selectedTab == 0 || feature.category.ordinal() == selectedTab - 1) {
                result.add(feature);
            }
        }
        return result;
    }

    private void drawCentered(DrawContext context, String value, int x, int y, int width, int color) {
        context.drawText(textRenderer, value, x + (width - textRenderer.getWidth(value)) / 2, y, color, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        int tabTop = panelY + HEADER_HEIGHT + 7;
        int tabHeight = 25;
        if (mouseX >= panelX + 15 && mouseX <= panelX + panelW - 15
                && mouseY >= tabTop && mouseY <= tabTop + tabHeight) {
            int tabWidth = (panelW - 30) / TABS.length;
            selectedTab = Math.min(TABS.length - 1,
                    Math.max(0, (int) ((mouseX - (panelX + 15)) / tabWidth)));
            scrollOffset = 0;
            return true;
        }

        int contentTop = panelY + HEADER_HEIGHT + TABS_HEIGHT;
        int contentBottom = panelY + panelH - FOOTER_HEIGHT;
        if (mouseX < panelX + 14 || mouseX > panelX + panelW - 14
                || mouseY < contentTop + 5 || mouseY >= contentBottom) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int rowStep = ROW_HEIGHT + ROW_GAP;
        int visibleIndex = (int) ((mouseY - contentTop - 5) / rowStep);
        int rowOffset = (int) ((mouseY - contentTop - 5) % rowStep);
        if (rowOffset >= ROW_HEIGHT) return true;

        List<NovaClient.Feature> features = filteredFeatures();
        int featureIndex = scrollOffset + visibleIndex;
        if (featureIndex >= 0 && featureIndex < features.size()) {
            features.get(featureIndex).toggle();
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int contentTop = panelY + HEADER_HEIGHT + TABS_HEIGHT;
        int contentBottom = panelY + panelH - FOOTER_HEIGHT;
        if (verticalAmount != 0 && mouseX >= panelX && mouseX <= panelX + panelW
                && mouseY >= contentTop && mouseY <= contentBottom) {
            int step = verticalAmount > 0 ? -1 : 1;
            scrollOffset += step;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}