package com.bankshelf;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

final class BankShelfOverlay extends Overlay
{
	private static final Color BACKGROUND = new Color(0x46, 0x3B, 0x2E, 0xF2);
	private static final Color ACCENT = new Color(0xE9, 0xBF, 0x6F);
	private static final Color BORDER_DARK = new Color(0x08, 0x06, 0x04, 0xEE);
	private static final Color BORDER_LIGHT = new Color(0x71, 0x64, 0x51, 0xB8);
	private static final Color MUTED = new Color(0xB8, 0xA0, 0x74);
	private static final Color CONTROL_TOP = new Color(0x77, 0x6C, 0x58, 0xF2);
	private static final Color CONTROL_BOTTOM = new Color(0x65, 0x5B, 0x4A, 0xF2);
	private static final Color CONTROL_HIGHLIGHT = new Color(0x8B, 0x7E, 0x67, 0xD8);
	private static final Color CONTROL_SHADOW = new Color(0x4D, 0x45, 0x38, 0xD8);
	private static final Color CONTROL_BORDER = new Color(0x05, 0x04, 0x03, 0xFF);
	private static final Color CONTROL_ICON = new Color(0x21, 0x1C, 0x15);
	private static final Color CONTROL_DISABLED_SURFACE = new Color(0x50, 0x49, 0x3D, 0xD8);
	private static final Color CONTROL_DISABLED_BORDER = new Color(0x21, 0x1D, 0x18, 0xB8);
	private static final Color VARIANT_BADGE_BACKGROUND = new Color(0x58, 0x49, 0x38, 0xC2);
	private static final Color VARIANT_BADGE_BORDER = new Color(0xA8, 0x8B, 0x63, 0xC8);

	private final Client client;
	private final BankShelfPlugin plugin;
	private final BankShelfConfig config;

	private volatile boolean rendered;
	private volatile Rectangle panelBounds = new Rectangle();
	private volatile Rectangle interactivePanelBounds = new Rectangle();
	private volatile Rectangle titleBounds = new Rectangle();
	private volatile Rectangle previousSectionBounds = new Rectangle();
	private volatile Rectangle nextSectionBounds = new Rectangle();
	private volatile Rectangle addSectionBounds = new Rectangle();
	private volatile List<Rectangle> slotBounds = Collections.emptyList();
	private volatile Rectangle permittedBounds = new Rectangle();
	private Widget cachedMovementRoot;
	private List<Widget> cachedMovementParentPath = Collections.emptyList();
	private BufferedImage panelSurface;
	private final BufferedImage[] hoveredControlSurfaces = new BufferedImage[ControlIcon.values().length];
	private boolean panelSurfaceValid;
	private PanelGeometry cachedPanelGeometry;
	private BankPanelAssets cachedPanelAssets;
	private Font cachedPanelFont;
	private Color cachedSlotBackground;
	private Color cachedSlotContour;
	private String cachedPanelTitle;
	private Color cachedPanelTitleColor;
	private boolean cachedMultipleSections;
	private boolean cachedHasPinnedItems;
	private Font cachedVariantBaseFont;
	private Font cachedVariantFont;
	private PanelGeometry cachedBoundsGeometry;
	private Rectangle cachedBoundsPanel = new Rectangle();
	private Rectangle cachedBoundsClip = new Rectangle();

	@Inject
	BankShelfOverlay(
		Client client,
		BankShelfPlugin plugin,
		BankShelfConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;

		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setPriority(Overlay.PRIORITY_HIGHEST);
		setMovable(false);
		setResizable(false);
		setSnappable(false);
		setResettable(false);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showPanel() || !plugin.isBankOpen())
		{
			clearBounds();
			discardPanelSurfaces();
			return null;
		}

		Rectangle permitted = permittedBounds;
		if (permitted.isEmpty())
		{
			clearBounds();
			discardPanelSurfaces();
			return null;
		}

		boolean draggingPanelItem = plugin.isDraggingPanelItem();
		int draggedPanelSourceSlot = plugin.getDraggedPanelSourceSlot();
		int activatedPanelSlot = plugin.getActivatedPanelVisibleSlot();
		PanelView view = plugin.getPanelView();
		PanelGeometry geometry = view.geometry;
		Point requestedLocation = plugin.getPanelLocation();
		Rectangle requestedPanel = new Rectangle(
			requestedLocation.x,
			requestedLocation.y,
			geometry.size.width,
			geometry.size.height);
		Point panelLocation = PanelGeometry.clampPanelLocation(
			requestedPanel,
			0,
			0,
			permitted);
		Rectangle absolutePanel = new Rectangle(
			panelLocation.x,
			panelLocation.y,
			geometry.size.width,
			geometry.size.height);

		Point mouse = logicalMousePoint(absolutePanel);
		boolean multipleSections = plugin.hasMultipleSections();
		String title = plugin.getActiveSectionName();
		int pageCount = plugin.getPageCount();
		if (pageCount > 1)
		{
			title += "  " + (plugin.getPage() + 1) + "/" + pageCount;
		}
		Color titleColor = plugin.getActiveSectionColor();
		Color slotBackground = config.slotBackground();
		Color slotContour = config.slotContour();
		BankPanelAssets assets = plugin.getBankPanelAssets();
		BufferedImage surface = cachedPanelSurface(
			geometry,
			assets,
			graphics.getFont(),
			title,
			titleColor,
			slotBackground,
			slotContour,
			multipleSections,
			view.hasPinnedItems);

		Graphics2D output = (Graphics2D) graphics.create();
		try
		{
			Rectangle host = currentOverlayBounds();
			output.translate(absolutePanel.x - host.x, absolutePanel.y - host.y);
			output.clip(new Rectangle(
				permitted.x - absolutePanel.x,
				permitted.y - absolutePanel.y,
				permitted.width,
				permitted.height));
			applyQualityHints(output);
			output.setFont(graphics.getFont());
			output.drawImage(surface, 0, 0, null);
			drawHoverState(
				output,
				geometry,
				mouse,
				multipleSections,
				plugin.isDraggingPanel(),
				plugin.getDraggedBankItemId() > 0 || draggingPanelItem,
				config.slotHoverHighlight(),
				config.slotDropHighlight());
			drawOutputItems(
				output,
				geometry,
				view.items,
				view.pendingMoveSourceSlot,
				draggingPanelItem,
				draggedPanelSourceSlot,
				activatedPanelSlot);
			drawDraggedPanelItem(output, absolutePanel);
			drawDraggedBankItem(output, absolutePanel);
		}
		finally
		{
			output.dispose();
		}

		updateBounds(geometry, absolutePanel, permitted);
		getBounds().setLocation(absolutePanel.getLocation());
		rendered = true;
		return new Dimension(geometry.size);
	}

	@Override
	public Rectangle getParentBounds()
	{
		return new Rectangle(permittedBounds);
	}

	private BufferedImage cachedPanelSurface(
		PanelGeometry geometry,
		BankPanelAssets assets,
		Font font,
		String title,
		Color titleColor,
		Color slotBackground,
		Color slotContour,
		boolean multipleSections,
		boolean hasPinnedItems)
	{
		if (panelSurfaceValid
			&& cachedPanelGeometry == geometry
			&& cachedPanelAssets == assets
			&& Objects.equals(cachedPanelFont, font)
			&& Objects.equals(cachedPanelTitle, title)
			&& Objects.equals(cachedPanelTitleColor, titleColor)
			&& Objects.equals(cachedSlotBackground, slotBackground)
			&& Objects.equals(cachedSlotContour, slotContour)
			&& cachedMultipleSections == multipleSections
			&& cachedHasPinnedItems == hasPinnedItems)
		{
			return panelSurface;
		}

		preparePanelSurface(geometry.size);
		Graphics2D canvas = panelSurface.createGraphics();
		try
		{
			canvas.setComposite(AlphaComposite.Clear);
			canvas.fillRect(0, 0, panelSurface.getWidth(), panelSurface.getHeight());
			canvas.setComposite(AlphaComposite.SrcOver);
			applyQualityHints(canvas);
			canvas.setFont(font);
			drawPanel(canvas, geometry, assets);
			drawHeader(canvas, geometry, title, titleColor, multipleSections);
			drawSlots(canvas, geometry, slotBackground, slotContour, hasPinnedItems);
		}
		finally
		{
			canvas.dispose();
		}

		cachedPanelGeometry = geometry;
		cachedPanelAssets = assets;
		cachedPanelFont = font;
		cachedPanelTitle = title;
		cachedPanelTitleColor = titleColor;
		cachedSlotBackground = slotBackground;
		cachedSlotContour = slotContour;
		cachedMultipleSections = multipleSections;
		cachedHasPinnedItems = hasPinnedItems;
		panelSurfaceValid = true;
		return panelSurface;
	}

	private void preparePanelSurface(Dimension logicalSize)
	{
		if (panelSurface == null
			|| panelSurface.getWidth() != logicalSize.width
			|| panelSurface.getHeight() != logicalSize.height)
		{
			panelSurface = new BufferedImage(
				logicalSize.width,
				logicalSize.height,
				BufferedImage.TYPE_INT_ARGB);
		}
	}

	private void discardPanelSurfaces()
	{
		panelSurface = null;
		panelSurfaceValid = false;
		cachedPanelGeometry = null;
		cachedPanelAssets = null;
		cachedPanelFont = null;
		cachedSlotBackground = null;
		cachedSlotContour = null;
		cachedPanelTitle = null;
		cachedPanelTitleColor = null;
		cachedVariantBaseFont = null;
		cachedVariantFont = null;
	}

	private void applyQualityHints(Graphics2D graphics)
	{
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
	}

	void refreshBankLayoutContext()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		if (bank == null || bank.isHidden())
		{
			plugin.updateBankLayoutContext(null, null);
			return;
		}

		Widget bankWindow = client.getWidget(InterfaceID.Bankmain.INFINITE);
		Widget movementContainer = bankWindow == null ? bank.getParent() : bankWindow.getParent();
		if (movementContainer == null)
		{
			movementContainer = bankWindow == null ? bank : bankWindow;
		}
		Rectangle movementBounds = effectiveParentBounds(movementContainer);
		Rectangle currentBankBounds = bank.getBounds();
		if (currentBankBounds.isEmpty() || movementBounds.isEmpty())
		{
			plugin.updateBankLayoutContext(null, null);
			return;
		}

		permittedBounds = new Rectangle(movementBounds);
		plugin.updateBankLayoutContext(currentBankBounds, movementBounds);

		Dimension panelSize = new Dimension(plugin.getPanelView().geometry.size);
		Point requestedLocation = plugin.getPanelLocation();
		Rectangle requestedPanel = new Rectangle(
			requestedLocation.x,
			requestedLocation.y,
			panelSize.width,
			panelSize.height);
		Point panelLocation = PanelGeometry.clampPanelLocation(
			requestedPanel,
			0,
			0,
			movementBounds);
		// Keep the requested location intact. Opening RuneLite's sidebar can briefly
		// narrow the canvas during Swing layout, and that temporary clamp must not
		// become the user's new saved position.
		setPreferredLocation(panelLocation);
		setPreferredSize(panelSize);
		getBounds().setSize(panelSize);
	}

	private Rectangle effectiveParentBounds(Widget movementRoot)
	{
		if (cachedMovementRoot != movementRoot)
		{
			cachedMovementRoot = movementRoot;
			cachedMovementParentPath = findMovementParentPath(movementRoot);
		}

		Rectangle nestedParentBounds = intersectWidgetBounds(cachedMovementParentPath);
		if (nestedParentBounds != null)
		{
			return nestedParentBounds;
		}

		Rectangle effective = null;
		for (Widget current = movementRoot.getParent(); current != null; current = current.getParent())
		{
			Rectangle bounds = current.getBounds();
			if (bounds.width <= 0 || bounds.height <= 0)
			{
				continue;
			}

			effective = effective == null
				? new Rectangle(bounds)
				: effective.intersection(bounds);
			if (effective.isEmpty())
			{
				return new Rectangle();
			}
		}

		return effective == null
			? new Rectangle(client.getRealDimensions())
			: effective;
	}

	private List<Widget> findMovementParentPath(Widget movementRoot)
	{
		Widget[] roots = client.getWidgetRoots();
		if (roots == null)
		{
			return Collections.emptyList();
		}

		for (Widget root : roots)
		{
			List<Widget> path = new ArrayList<>();
			Set<Widget> visited = Collections.newSetFromMap(new IdentityHashMap<>());
			if (findMovementParentPath(root, movementRoot, path, visited))
			{
				return Collections.unmodifiableList(new ArrayList<>(path));
			}
		}
		return Collections.emptyList();
	}

	private Rectangle intersectWidgetBounds(List<Widget> widgets)
	{
		Rectangle effective = null;
		for (Widget widget : widgets)
		{
			Rectangle bounds = widget.getBounds();
			if (bounds.width <= 0 || bounds.height <= 0)
			{
				continue;
			}

			effective = effective == null
				? new Rectangle(bounds)
				: effective.intersection(bounds);
			if (effective.isEmpty())
			{
				return effective;
			}
		}
		return effective;
	}

	private boolean findMovementParentPath(
		Widget current,
		Widget target,
		List<Widget> path,
		Set<Widget> visited)
	{
		if (current == null || !visited.add(current))
		{
			return false;
		}

		if (sameWidget(current, target))
		{
			return !path.isEmpty();
		}

		path.add(current);

		Widget[][] childGroups = {
			current.getDynamicChildren(),
			current.getStaticChildren(),
			current.getNestedChildren()
		};
		for (Widget[] children : childGroups)
		{
			if (children == null)
			{
				continue;
			}

			for (Widget child : children)
			{
				if (findMovementParentPath(
					child,
					target,
					path,
					visited))
				{
					return true;
				}
			}
		}
		path.remove(path.size() - 1);
		return false;
	}

	private boolean sameWidget(Widget first, Widget second)
	{
		return first == second
			|| first.getId() == second.getId() && first.getIndex() == second.getIndex();
	}

	void clearBankLayoutContext()
	{
		cachedMovementRoot = null;
		cachedMovementParentPath = Collections.emptyList();
		permittedBounds = new Rectangle();
		clearBounds();
		discardPanelSurfaces();
	}

	private void drawPanel(
		Graphics2D graphics,
		PanelGeometry geometry,
		BankPanelAssets assets)
	{
		int width = geometry.size.width;
		int height = geometry.size.height;
		int headerHeight = geometry.header.height;
		if (assets.hasSurface())
		{
			drawBankSurface(graphics, assets, new Rectangle(0, 0, width, height));
		}
		else
		{
			graphics.setColor(BACKGROUND);
			graphics.fillRect(0, 0, width, height);
		}

		if (assets.isComplete())
		{
			drawBankFrame(graphics, assets, width, height, headerHeight);
		}
		else
		{
			drawFallbackFrame(graphics, width, height, headerHeight);
		}
	}

	private void drawBankSurface(
		Graphics2D graphics,
		BankPanelAssets assets,
		Rectangle bounds)
	{
		Paint oldPaint = graphics.getPaint();
		Composite oldComposite = graphics.getComposite();
		float opacity = Math.max(0f, Math.min(1f, assets.surfaceOpacity));
		graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, opacity));
		if (assets.texture != null)
		{
			if (assets.textureTiling)
			{
				graphics.setPaint(new TexturePaint(
					assets.texture,
					new Rectangle(
						0,
						0,
						Math.max(1, assets.texture.getWidth()),
						Math.max(1, assets.texture.getHeight()))));
				graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
			}
			else
			{
				graphics.drawImage(
					assets.texture,
					bounds.x,
					bounds.y,
					bounds.width,
					bounds.height,
					null);
			}
		}
		else
		{
			graphics.setColor(assets.surfaceColor);
			graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
		}
		graphics.setPaint(oldPaint);
		graphics.setComposite(oldComposite);
	}

	private void drawBankFrame(
		Graphics2D graphics,
		BankPanelAssets assets,
		int width,
		int height,
		int headerHeight)
	{
		int borderSize = assets.borderSize;
		int separatorSize = assets.separatorSize;
		drawTiledHorizontal(
			graphics,
			assets.top,
			new Rectangle(borderSize, 0, Math.max(1, width - borderSize * 2), borderSize));
		drawTiledHorizontal(
			graphics,
			assets.bottom,
			new Rectangle(
				borderSize,
				height - borderSize,
				Math.max(1, width - borderSize * 2),
				borderSize));
		drawTiledVertical(
			graphics,
			assets.left,
			new Rectangle(0, borderSize, borderSize, Math.max(1, height - borderSize * 2)));
		drawTiledVertical(
			graphics,
			assets.right,
			new Rectangle(
				width - borderSize,
				borderSize,
				borderSize,
				Math.max(1, height - borderSize * 2)));

		graphics.drawImage(assets.topLeft, 0, 0, null);
		graphics.drawImage(
			assets.topRight,
			width - assets.topRight.getWidth(),
			0,
			null);
		graphics.drawImage(
			assets.bottomLeft,
			0,
			height - assets.bottomLeft.getHeight(),
			null);
		graphics.drawImage(
			assets.bottomRight,
			width - assets.bottomRight.getWidth(),
			height - assets.bottomRight.getHeight(),
			null);
		Rectangle separatorBounds = new Rectangle(
			borderSize,
			headerHeight - separatorSize / 2,
			Math.max(1, width - borderSize * 2),
			separatorSize);
		if (assets.separator != null)
		{
			drawTiledHorizontal(graphics, assets.separator, separatorBounds);
		}
		else
		{
			graphics.setColor(assets.separatorColor);
			graphics.fill(separatorBounds);
		}
	}

	private void drawTiledHorizontal(Graphics2D graphics, BufferedImage image, Rectangle bounds)
	{
		int tileWidth = Math.max(
			1,
			(int) Math.round(image.getWidth() * bounds.height / (double) Math.max(1, image.getHeight())));
		java.awt.Shape oldClip = graphics.getClip();
		graphics.clip(bounds);
		for (int x = bounds.x; x < bounds.x + bounds.width; x += tileWidth)
		{
			graphics.drawImage(image, x, bounds.y, tileWidth, bounds.height, null);
		}
		graphics.setClip(oldClip);
	}

	private void drawTiledVertical(Graphics2D graphics, BufferedImage image, Rectangle bounds)
	{
		int tileHeight = Math.max(
			1,
			(int) Math.round(image.getHeight() * bounds.width / (double) Math.max(1, image.getWidth())));
		java.awt.Shape oldClip = graphics.getClip();
		graphics.clip(bounds);
		for (int y = bounds.y; y < bounds.y + bounds.height; y += tileHeight)
		{
			graphics.drawImage(image, bounds.x, y, bounds.width, tileHeight, null);
		}
		graphics.setClip(oldClip);
	}

	private void drawFallbackFrame(Graphics2D graphics, int width, int height, int headerHeight)
	{
		Stroke oldStroke = graphics.getStroke();
		graphics.setStroke(new BasicStroke(4f));
		graphics.setColor(BORDER_DARK);
		graphics.drawRect(2, 2, Math.max(1, width - 5), Math.max(1, height - 5));
		graphics.setStroke(new BasicStroke(2f));
		graphics.setColor(BORDER_LIGHT);
		graphics.drawRect(5, 5, Math.max(1, width - 11), Math.max(1, height - 11));
		graphics.setStroke(new BasicStroke(4f));
		graphics.setColor(BORDER_DARK);
		graphics.drawLine(4, headerHeight, width - 5, headerHeight);
		graphics.setStroke(new BasicStroke(1f));
		graphics.setColor(BORDER_LIGHT);
		graphics.drawLine(5, headerHeight + 2, width - 6, headerHeight + 2);
		graphics.setStroke(oldStroke);
	}

	private void drawHeader(
		Graphics2D graphics,
		PanelGeometry geometry,
		String title,
		Color titleColor,
		boolean multipleSections)
	{
		drawControl(
			graphics,
			geometry.previousSection,
			ControlIcon.PREVIOUS,
			false,
			multipleSections);
		drawControl(
			graphics,
			geometry.nextSection,
			ControlIcon.NEXT,
			false,
			multipleSections);
		drawControl(
			graphics,
			geometry.addSection,
			ControlIcon.ADD,
			false,
			true);
		Font oldFont = graphics.getFont();
		graphics.setFont(FontManager.getRunescapeBoldFont());
		drawCenteredText(
			graphics,
			title,
			geometry.titleText,
			titleColor);
		graphics.setFont(oldFont);
	}

	private void drawControl(
		Graphics2D graphics,
		Rectangle bounds,
		ControlIcon icon,
		boolean hovered,
		boolean enabled)
	{
		int innerX = bounds.x + 1;
		int innerY = bounds.y + 1;
		int innerWidth = Math.max(1, bounds.width - 2);
		int innerHeight = Math.max(1, bounds.height - 2);

		if (!enabled)
		{
			graphics.setColor(CONTROL_DISABLED_BORDER);
			graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
			graphics.setColor(CONTROL_DISABLED_SURFACE);
			graphics.fillRect(innerX, innerY, innerWidth, innerHeight);
			drawControlIcon(graphics, bounds, icon, false, false);
			return;
		}

		Color top = hovered ? CONTROL_BOTTOM : CONTROL_TOP;
		Color bottom = hovered ? CONTROL_TOP : CONTROL_BOTTOM;
		Color topLeft = hovered ? CONTROL_SHADOW : CONTROL_HIGHLIGHT;
		Color bottomRight = hovered ? CONTROL_HIGHLIGHT : CONTROL_SHADOW;
		graphics.setColor(CONTROL_BORDER);
		graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
		Paint oldPaint = graphics.getPaint();
		graphics.setPaint(new GradientPaint(
			innerX,
			innerY,
			top,
			innerX,
			innerY + innerHeight,
			bottom));
		graphics.fillRect(innerX, innerY, innerWidth, innerHeight);
		graphics.setPaint(oldPaint);

		graphics.setColor(topLeft);
		graphics.drawLine(innerX, innerY, innerX + innerWidth - 1, innerY);
		graphics.drawLine(innerX, innerY, innerX, innerY + innerHeight - 1);
		graphics.setColor(bottomRight);
		graphics.drawLine(
			innerX,
			innerY + innerHeight - 1,
			innerX + innerWidth - 1,
			innerY + innerHeight - 1);
		graphics.drawLine(
			innerX + innerWidth - 1,
			innerY,
			innerX + innerWidth - 1,
			innerY + innerHeight - 1);

		drawControlIcon(graphics, bounds, icon, hovered, enabled);
	}

	private void drawControlIcon(
		Graphics2D graphics,
		Rectangle bounds,
		ControlIcon icon,
		boolean pressed,
		boolean enabled)
	{
		int centerX = bounds.x + bounds.width / 2 + (pressed ? 1 : 0);
		int centerY = bounds.y + bounds.height / 2 + (pressed ? 1 : 0);
		Color iconColor = enabled
			? CONTROL_ICON
			: new Color(CONTROL_ICON.getRed(), CONTROL_ICON.getGreen(), CONTROL_ICON.getBlue(), 0x58);
		graphics.setColor(iconColor);
		if (icon == ControlIcon.ADD)
		{
			Stroke oldStroke = graphics.getStroke();
			graphics.setStroke(new BasicStroke(3f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
			graphics.drawLine(centerX - 7, centerY, centerX + 7, centerY);
			graphics.drawLine(centerX, centerY - 7, centerX, centerY + 7);
			graphics.setStroke(oldStroke);
			return;
		}

		int direction = icon == ControlIcon.PREVIOUS ? -1 : 1;
		Polygon arrow = new Polygon(
			new int[]{centerX + direction * 7, centerX - direction * 5, centerX - direction * 5},
			new int[]{centerY, centerY - 8, centerY + 8},
			3);
		graphics.fillPolygon(arrow);
	}

	private void drawSlots(
		Graphics2D graphics,
		PanelGeometry geometry,
		Color slotBackground,
		Color slotContour,
		boolean hasPinnedItem)
	{
		for (int slotIndex = 0; slotIndex < geometry.slots.size(); slotIndex++)
		{
			Rectangle cell = geometry.cells.get(slotIndex);
			drawSlot(graphics, cell, slotBackground, slotContour);
		}

		if (!hasPinnedItem)
		{
			drawCenteredText(graphics, "Drag bank items here", geometry.grid, MUTED);
		}
	}

	private void drawSlot(
		Graphics2D graphics,
		Rectangle visualCell,
		Color slotBackground,
		Color slotContour)
	{
		graphics.setColor(slotBackground);
		graphics.fillRect(
			visualCell.x,
			visualCell.y,
			visualCell.width,
			visualCell.height);
		graphics.setColor(slotContour);
		graphics.drawRect(
			visualCell.x,
			visualCell.y,
			visualCell.width - 1,
			visualCell.height - 1);
	}

	private void drawHoverState(
		Graphics2D graphics,
		PanelGeometry geometry,
		Point mouse,
		boolean multipleSections,
		boolean draggingPanel,
		boolean dropping,
		Color hoverHighlight,
		Color dropHighlight)
	{
		if (draggingPanel)
		{
			return;
		}

		if (multipleSections && geometry.previousSection.contains(mouse))
		{
			drawHoveredControl(graphics, geometry.previousSection, ControlIcon.PREVIOUS);
		}
		else if (multipleSections && geometry.nextSection.contains(mouse))
		{
			drawHoveredControl(graphics, geometry.nextSection, ControlIcon.NEXT);
		}
		else if (geometry.addSection.contains(mouse))
		{
			drawHoveredControl(graphics, geometry.addSection, ControlIcon.ADD);
		}

		int hoveredSlot = logicalSlotAt(geometry, mouse);
		if (hoveredSlot < 0)
		{
			return;
		}

		Rectangle visualCell = geometry.cells.get(hoveredSlot);
		graphics.setColor(dropping ? dropHighlight : hoverHighlight);
		graphics.fillRect(
			visualCell.x + 1,
			visualCell.y + 1,
			Math.max(1, visualCell.width - 2),
			Math.max(1, visualCell.height - 2));
	}

	private int logicalSlotAt(PanelGeometry geometry, Point point)
	{
		for (int slot = 0; slot < geometry.slots.size(); slot++)
		{
			if (geometry.slots.get(slot).contains(point))
			{
				return slot;
			}
		}
		return -1;
	}

	private void drawHoveredControl(
		Graphics2D graphics,
		Rectangle bounds,
		ControlIcon icon)
	{
		BufferedImage image = hoveredControlSurfaces[icon.ordinal()];
		if (image == null)
		{
			image = createHoveredControlSurface(bounds.getSize(), icon);
			hoveredControlSurfaces[icon.ordinal()] = image;
		}
		graphics.drawImage(image, bounds.x, bounds.y, null);
	}

	private BufferedImage createHoveredControlSurface(Dimension size, ControlIcon icon)
	{
		BufferedImage surface = new BufferedImage(
			size.width,
			size.height,
			BufferedImage.TYPE_INT_ARGB);
		Graphics2D canvas = surface.createGraphics();
		try
		{
			applyQualityHints(canvas);
			drawControl(canvas, new Rectangle(size), icon, true, true);
		}
		finally
		{
			canvas.dispose();
		}
		return surface;
	}

	private void drawOutputItems(
		Graphics2D graphics,
		PanelGeometry geometry,
		List<ResolvedItem> items,
		int pendingMoveSourceSlot,
		boolean draggingPanelItem,
		int draggedPanelSourceSlot,
		int activatedPanelSlot)
	{
		for (int slotIndex = 0; slotIndex < geometry.slots.size(); slotIndex++)
		{
			ResolvedItem item = slotIndex < items.size() ? items.get(slotIndex) : ResolvedItem.empty();
			if (!item.isPinned())
			{
				continue;
			}

			Rectangle logicalSlot = geometry.slots.get(slotIndex);
			boolean sourceOfDrag = pendingMoveSourceSlot == slotIndex
				|| draggingPanelItem && draggedPanelSourceSlot == slotIndex;
			float availabilityOpacity = item.isAvailable() ? 1f : 0.38f;
			float interactionOpacity = sourceOfDrag
				? 0.24f
				: activatedPanelSlot == slotIndex ? 0.52f : 1f;
			float opacity = availabilityOpacity * interactionOpacity;
			int spriteQuantity = item.isAvailable() ? item.quantity : 1;
			BufferedImage image = plugin.getItemImage(item.displayItemId, spriteQuantity);
			if (image != null)
			{
				drawItemImage(graphics, image, logicalSlot, opacity);
			}

			if (item.pinnedItem.matchVariations)
			{
				drawVariantBadge(graphics, logicalSlot, variantFont(graphics.getFont()));
			}
		}
	}

	private Font variantFont(Font baseFont)
	{
		if (!Objects.equals(cachedVariantBaseFont, baseFont))
		{
			cachedVariantBaseFont = baseFont;
			cachedVariantFont = baseFont.deriveFont(
				Font.BOLD,
				Math.max(7f, baseFont.getSize2D() * 0.85f));
		}
		return cachedVariantFont;
	}

	private void drawVariantBadge(Graphics2D graphics, Rectangle slot, Font badgeFont)
	{
		Rectangle badge = new Rectangle(slot.x + slot.width - 13, slot.y + 2, 11, 11);
		graphics.setColor(VARIANT_BADGE_BACKGROUND);
		graphics.fillRect(badge.x, badge.y, badge.width, badge.height);
		graphics.setColor(VARIANT_BADGE_BORDER);
		graphics.drawRect(badge.x, badge.y, Math.max(1, badge.width - 1), Math.max(1, badge.height - 1));
		Font oldFont = graphics.getFont();
		graphics.setFont(badgeFont);
		drawCenteredText(graphics, "V", badge, ACCENT);
		graphics.setFont(oldFont);
	}

	private void drawDraggedPanelItem(Graphics2D graphics, Rectangle absolutePanel)
	{
		if (!plugin.isDraggingPanelItem())
		{
			return;
		}

		ResolvedItem item = plugin.getDraggedPanelItem();
		if (item == null || !item.isPinned())
		{
			return;
		}

		Point mouse = logicalMousePoint(absolutePanel);
		Rectangle follower = new Rectangle(mouse.x - 18, mouse.y - 16, 36, 32);
		int spriteQuantity = item.isAvailable() ? item.quantity : 1;
		BufferedImage image = plugin.getItemImage(item.displayItemId, spriteQuantity);
		float opacity = 0.88f;
		if (image != null)
		{
			drawItemImage(graphics, image, follower, opacity);
		}
	}

	private void drawDraggedBankItem(Graphics2D graphics, Rectangle absolutePanel)
	{
		if (!plugin.isDraggingBankItemOverPanel())
		{
			return;
		}

		int itemId = plugin.getDraggedBankItemId();
		if (itemId <= 0)
		{
			return;
		}

		Point mouse = logicalMousePoint(absolutePanel);
		Rectangle follower = new Rectangle(mouse.x - 18, mouse.y - 16, 36, 32);
		int quantity = plugin.getDraggedBankItemQuantity();
		BufferedImage image = plugin.getItemImage(itemId, Math.max(1, quantity));
		if (image != null)
		{
			drawItemImage(graphics, image, follower, quantity > 0 ? 0.88f : 0.38f);
		}
	}

	private void drawItemImage(Graphics2D graphics, BufferedImage image, Rectangle bounds, float opacity)
	{
		float safeOpacity = Math.max(0f, Math.min(1f, opacity));
		if (safeOpacity >= 1f)
		{
			drawItemImage(graphics, image, bounds);
			return;
		}

		Composite oldComposite = graphics.getComposite();
		graphics.setComposite(AlphaComposite.getInstance(
			AlphaComposite.SRC_OVER,
			safeOpacity));
		drawItemImage(graphics, image, bounds);
		graphics.setComposite(oldComposite);
	}

	private void drawItemImage(Graphics2D graphics, BufferedImage image, Rectangle bounds)
	{
		if (image.getWidth() == bounds.width && image.getHeight() == bounds.height)
		{
			graphics.drawImage(image, bounds.x, bounds.y, null);
			return;
		}
		graphics.drawImage(image, bounds.x, bounds.y, bounds.width, bounds.height, null);
	}

	private void drawCenteredText(Graphics2D graphics, String text, Rectangle bounds, Color color)
	{
		FontMetrics metrics = graphics.getFontMetrics();
		String fitted = fitText(metrics, text, Math.max(1, bounds.width - 4));
		int x = bounds.x + (bounds.width - metrics.stringWidth(fitted)) / 2;
		int y = bounds.y + ((bounds.height - metrics.getHeight()) / 2) + metrics.getAscent();
		graphics.setColor(color);
		graphics.drawString(fitted, x, y);
	}

	private String fitText(FontMetrics metrics, String text, int width)
	{
		if (metrics.stringWidth(text) <= width)
		{
			return text;
		}

		String ellipsis = "...";
		for (int end = text.length(); end > 0; end--)
		{
			String candidate = text.substring(0, end) + ellipsis;
			if (metrics.stringWidth(candidate) <= width)
			{
				return candidate;
			}
		}
		return "";
	}

	private Point logicalMousePoint(Rectangle absolutePanel)
	{
		if (plugin.isDraggingPanel())
		{
			return new Point(-1, -1);
		}

		Point pointer = plugin.getPointerCanvasPoint();
		return new Point(
			pointer.x - absolutePanel.x,
			pointer.y - absolutePanel.y);
	}

	private void updateBounds(
		PanelGeometry geometry,
		Rectangle absolutePanel,
		Rectangle clipBounds)
	{
		if (cachedBoundsGeometry == geometry
			&& cachedBoundsPanel.equals(absolutePanel)
			&& cachedBoundsClip.equals(clipBounds))
		{
			return;
		}

		panelBounds = new Rectangle(absolutePanel);
		interactivePanelBounds = clipped(absolutePanel, clipBounds);
		titleBounds = clipped(toCanvas(geometry.title, absolutePanel), clipBounds);
		previousSectionBounds = clipped(toCanvas(geometry.previousSection, absolutePanel), clipBounds);
		nextSectionBounds = clipped(toCanvas(geometry.nextSection, absolutePanel), clipBounds);
		addSectionBounds = clipped(toCanvas(geometry.addSection, absolutePanel), clipBounds);
		List<Rectangle> canvasSlots = new ArrayList<>(geometry.slots.size());
		for (Rectangle slot : geometry.slots)
		{
			canvasSlots.add(clipped(toCanvas(slot, absolutePanel), clipBounds));
		}
		slotBounds = Collections.unmodifiableList(canvasSlots);
		cachedBoundsGeometry = geometry;
		cachedBoundsPanel = new Rectangle(absolutePanel);
		cachedBoundsClip = new Rectangle(clipBounds);
	}

	private Rectangle currentOverlayBounds()
	{
		Rectangle bounds = getBounds();
		Point preferred = getPreferredLocation();
		if ((bounds.width <= 0 || bounds.height <= 0) && preferred != null)
		{
			return new Rectangle(preferred.x, preferred.y, 0, 0);
		}
		return bounds;
	}

	private Rectangle toCanvas(Rectangle logical, Rectangle absolutePanel)
	{
		return new Rectangle(
			absolutePanel.x + logical.x,
			absolutePanel.y + logical.y,
			logical.width,
			logical.height);
	}

	private Rectangle clipped(Rectangle bounds, Rectangle clipBounds)
	{
		return PanelGeometry.clipToPermittedBounds(bounds, clipBounds);
	}

	boolean isRendered()
	{
		return rendered;
	}

	boolean contains(Point point)
	{
		return rendered && interactivePanelBounds.contains(point);
	}

	boolean isTitle(Point point)
	{
		return rendered && titleBounds.contains(point);
	}

	boolean isPreviousSection(Point point)
	{
		return rendered && previousSectionBounds.contains(point);
	}

	boolean isNextSection(Point point)
	{
		return rendered && nextSectionBounds.contains(point);
	}

	boolean isAddSection(Point point)
	{
		return rendered && addSectionBounds.contains(point);
	}

	int slotAt(Point point)
	{
		if (!rendered)
		{
			return -1;
		}

		List<Rectangle> slots = slotBounds;
		for (int slot = 0; slot < slots.size(); slot++)
		{
			if (slots.get(slot).contains(point))
			{
				return slot;
			}
		}
		return -1;
	}

	Rectangle getPanelBounds()
	{
		return new Rectangle(panelBounds);
	}

	Rectangle getPermittedBounds()
	{
		return new Rectangle(permittedBounds);
	}

	private void clearBounds()
	{
		rendered = false;
		panelBounds = new Rectangle();
		interactivePanelBounds = new Rectangle();
		titleBounds = new Rectangle();
		previousSectionBounds = new Rectangle();
		nextSectionBounds = new Rectangle();
		addSectionBounds = new Rectangle();
		slotBounds = Collections.emptyList();
		cachedBoundsGeometry = null;
		cachedBoundsPanel = new Rectangle();
		cachedBoundsClip = new Rectangle();
	}

	private enum ControlIcon
	{
		PREVIOUS,
		NEXT,
		ADD
	}
}
