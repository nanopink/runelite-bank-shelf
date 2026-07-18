package com.bankshelf;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptID;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetSizeMode;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemVariationMapping;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.input.MouseListener;
import net.runelite.client.input.MouseManager;
import net.runelite.client.input.MouseWheelListener;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.components.colorpicker.ColorPickerManager;
import net.runelite.client.ui.components.colorpicker.RuneliteColorPicker;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Bank Shelf",
	description = "Adds customizable quick-access sections to the bank",
	tags = {"bank", "quick access", "pinned items", "favorites", "favourites", "teleports", "potions", "bank tabs", "bank tags"}
)
public class BankShelfPlugin extends Plugin implements MouseListener, MouseWheelListener
{
	private static final String LEGACY_CONFIG_GROUP = "unfinishedplugin";
	private static final String LEGACY_OVERLAY_NAME = "unfinishedpluginoverlay";
	private static final String PANEL_DATA_KEY = "panelData";
	private static final String ACTIVE_SECTION_KEY = "activeSection";
	private static final String COLUMNS_KEY = "columns";
	private static final String ROWS_KEY = "rows";
	private static final String PANEL_THEME_KEY = "panelTheme";
	private static final String SLOT_SPACING_X_KEY = "slotSpacingX";
	private static final String SLOT_SPACING_Y_KEY = "slotSpacingY";
	private static final String CONTENT_PADDING_KEY = "contentPadding";
	private static final String SLOT_PADDING_KEY = "slotPadding";
	private static final String SLOT_BACKGROUND_KEY = "slotBackground";
	private static final String LEGACY_CELL_PADDING_KEY = "cellPadding";
	private static final String LEGACY_CELL_BACKGROUND_KEY = "cellBackground";
	private static final String LEGACY_CONTENT_PADDING_X_KEY = "contentPaddingX";
	private static final String LEGACY_CONTENT_PADDING_Y_KEY = "contentPaddingY";
	private static final String VARIANT_ORDER_KEY = "variantOrder";
	private static final String PANEL_LOCATION_INITIALIZED_KEY = "panelLocationInitialized";
	private static final String PANEL_LOCATION_X_KEY = "panelLocationX";
	private static final String PANEL_LOCATION_Y_KEY = "panelLocationY";
	private static final String RUNELITE_CONFIG_GROUP = "runelite";
	private static final String OVERLAY_LOCATION_SUFFIX = "_preferredLocation";
	private static final String OVERLAY_SIZE_SUFFIX = "_preferredSize";
	private static final int MAX_SECTION_NAME_LENGTH = 24;
	private static final int DEFAULT_PANEL_GAP = 8;
	private static final int BANK_SURFACE_LOOKUP_ATTEMPTS = 10;
	private static final long ITEM_ACTIVATION_FEEDBACK_NANOS = 130_000_000L;
	private static final Pattern VARIANT_NUMBER = Pattern.compile("\\((\\d+)\\)$");
	private static final int BANK_ACTION_DEFAULT_QUANTITY = 0;
	private static final int BANK_ACTION_WITHDRAW_ONE = 1;
	private static final int BANK_ACTION_WITHDRAW_FIVE = 2;
	private static final int BANK_ACTION_WITHDRAW_TEN = 3;
	private static final int BANK_ACTION_REQUESTED_QUANTITY = 4;
	private static final int BANK_ACTION_WITHDRAW_X = 5;
	private static final int BANK_ACTION_WITHDRAW_ALL = 6;
	private static final int BANK_ACTION_WITHDRAW_ALL_BUT_ONE = 7;
	private static final int BANK_ACTION_PLACEHOLDER = 9;
	private static final int BANK_ACTION_EXAMINE = 10;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private Gson gson;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ChatboxPanelManager chatboxPanelManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ColorPickerManager colorPickerManager;

	@Inject
	private MouseManager mouseManager;

	@Inject
	private BankShelfConfig config;

	@Inject
	private BankShelfOverlay overlay;

	private QuickAccessData data = new QuickAccessData();
	private int activeSection;
	private int page;
	private volatile int draggedBankItemId = -1;
	private volatile int draggedBankItemQuantity;
	private volatile boolean draggedBankItemOverPanel;
	private volatile boolean draggingPanel;
	private Point panelDragOffset = new Point();
	private volatile Point pointerCanvas = new Point(-1, -1);
	private volatile int pressedPanelVisibleSlot = -1;
	private int pressedPanelAbsoluteSlot = -1;
	private Point pressedPanelPoint = new Point();
	private volatile boolean draggingPanelItem;
	private volatile ResolvedItem draggedPanelItem = ResolvedItem.empty();
	private boolean contextMenuInteraction;
	private String serializedData = "";
	private volatile boolean bankDirty = true;
	private volatile PanelView panelView = PanelView.initial();
	private PanelGeometry layoutGeometry;
	private int layoutColumns = -1;
	private int layoutRows = -1;
	private int layoutSpacingX = -1;
	private int layoutSpacingY = -1;
	private int layoutSlotPadding = -1;
	private int layoutContentPadding = -1;
	private BankSnapshot bankSnapshot = BankSnapshot.empty();
	private final Map<Long, BufferedImage> itemImages = new HashMap<>();
	private final Map<Integer, Integer> variantNumbers = new HashMap<>();
	private int gameTick;
	private int predictedVariantBankTick = -1;
	private BankSnapshot predictedVariantBank;
	private volatile int activatedPanelVisibleSlot = -1;
	private volatile int activatedPanelSection = -1;
	private volatile int activatedPanelPage = -1;
	private volatile long activatedPanelUntilNanos;
	private volatile BankPanelAssets bankPanelAssets = BankPanelAssets.empty();
	private volatile PanelTheme loadedPanelTheme;
	private int bankSurfaceLookupAttempts;
	private Rectangle lastMovementBounds = new Rectangle();
	private volatile Point panelLocation = new Point();
	private boolean panelLocationInitialized;
	private Point legacyPanelOffset;
	private Point legacyPanelAbsoluteLocation;
	private Widget bankDropBlocker;
	private Widget bankDropBlockerParent;
	private Widget suppressedBankDragWidget;
	private int suppressedBankDragWidgetOpacity;
	private volatile boolean placeholderRepairPending;

	@Provides
	BankShelfConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BankShelfConfig.class);
	}

	@Override
	protected void startUp()
	{
		migrateLegacyConfigGroup();
		migrateCellSettings();
		migrateSplitContentPadding();
		loadData(config.panelData());
		activeSection = clampSection(config.activeSection());
		page = 0;
		panelLocationInitialized = config.panelLocationInitialized();
		panelLocation = new Point(config.panelLocationX(), config.panelLocationY());
		if (!panelLocationInitialized)
		{
			if (config.panelOffsetInitialized())
			{
				legacyPanelOffset = new Point(config.panelOffsetX(), config.panelOffsetY());
			}
			else
			{
				legacyPanelAbsoluteLocation = configManager.getConfiguration(
					RUNELITE_CONFIG_GROUP,
					LEGACY_OVERLAY_NAME + OVERLAY_LOCATION_SUFFIX,
					Point.class);
				if (legacyPanelAbsoluteLocation == null)
				{
					legacyPanelAbsoluteLocation = configManager.getConfiguration(
						RUNELITE_CONFIG_GROUP,
						overlay.getName() + OVERLAY_LOCATION_SUFFIX,
						Point.class);
				}
			}
		}
		clearOverlayPreferences(LEGACY_OVERLAY_NAME);
		clearOverlayPreferences(overlay.getName());
		overlayManager.add(overlay);
		mouseManager.registerMouseListener(this);
		mouseManager.registerMouseWheelListener(this);
		markViewDirty();
		log.debug("Bank Shelf started");
	}

	@Override
	protected void shutDown()
	{
		mouseManager.unregisterMouseWheelListener(this);
		mouseManager.unregisterMouseListener(this);
		overlayManager.remove(overlay);
		panelView = PanelView.initial();
		layoutGeometry = null;
		layoutColumns = -1;
		layoutRows = -1;
		layoutSpacingX = -1;
		layoutSpacingY = -1;
		layoutSlotPadding = -1;
		layoutContentPadding = -1;
		bankSnapshot = BankSnapshot.empty();
		itemImages.clear();
		variantNumbers.clear();
		invalidatePredictedVariantBank();
		bankPanelAssets = BankPanelAssets.empty();
		loadedPanelTheme = null;
		bankSurfaceLookupAttempts = 0;
		placeholderRepairPending = false;
		clearBankDropBlocker();
		clearBankLayoutContext();
		resetMouseInteraction();
		log.debug("Bank Shelf stopped");
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.BANK)
		{
			bankSnapshot = snapshotBank(event.getItemContainer());
			bankDirty = true;
			invalidatePredictedVariantBank();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		gameTick++;
		invalidatePredictedVariantBank();
		if (!isBankOpen())
		{
			activatedPanelVisibleSlot = -1;
			return;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!BankShelfConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		switch (event.getKey())
		{
			case PANEL_DATA_KEY:
				if (!Objects.equals(serializedData, valueOrEmpty(event.getNewValue())))
				{
					loadData(event.getNewValue());
					activeSection = clampSection(activeSection);
					page = 0;
					markViewDirty();
				}
				break;
			case ACTIVE_SECTION_KEY:
				activeSection = clampSection(parseInt(event.getNewValue(), activeSection));
				page = 0;
				markViewDirty();
				break;
			case COLUMNS_KEY:
			case ROWS_KEY:
			case SLOT_SPACING_X_KEY:
			case SLOT_SPACING_Y_KEY:
			case CONTENT_PADDING_KEY:
			case SLOT_PADDING_KEY:
				markViewDirty();
				break;
			case PANEL_THEME_KEY:
				loadedPanelTheme = null;
				break;
			case VARIANT_ORDER_KEY:
				bankDirty = true;
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onPostClientTick(PostClientTick event)
	{
		if (placeholderRepairPending)
		{
			repairPinnedPlaceholders();
		}
		if (bankDirty)
		{
			refreshVisibleItems();
		}
		overlay.refreshBankLayoutContext();
		updateBankDropBlocker();
		loadBankPanelAssets();
		trackDraggedBankItem();
	}

	@Subscribe
	public void onFocusChanged(FocusChanged event)
	{
		if (!event.isFocused())
		{
			resetMouseInteraction();
			client.setDraggedOnWidget(null);
		}
	}

	private void loadBankPanelAssets()
	{
		PanelTheme selectedTheme = config.panelTheme();
		if (selectedTheme == null)
		{
			selectedTheme = PanelTheme.BANK;
		}
		if (!isBankOpen()
			|| bankPanelAssets.isComplete() && selectedTheme == loadedPanelTheme)
		{
			return;
		}

		BankPanelAssets currentAssets = bankPanelAssets;
		BufferedImage texture = currentAssets.texture;
		Color surfaceColor = currentAssets.surfaceColor;
		float surfaceOpacity = currentAssets.surfaceOpacity;
		boolean textureTiling = currentAssets.textureTiling;
		if (!currentAssets.hasSurface())
		{
			Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
			Widget frame = client.getWidget(InterfaceID.Bankmain.FRAME);
			Widget surface = bank == null || frame == null
				? null
				: findBankSurfaceWidget(frame, bank.getBounds());
			if (surface != null)
			{
				int spriteId = surface.getSpriteId();
				if (spriteId >= 0)
				{
					texture = spriteManager.getSprite(spriteId, 0);
				}
				if (surface.getType() == WidgetType.RECTANGLE && surface.isFilled())
				{
					surfaceColor = new Color(surface.getTextColor() & 0xFFFFFF);
				}
				surfaceOpacity = (255 - Math.max(0, Math.min(255, surface.getOpacity()))) / 255f;
				textureTiling = surface.getSpriteTiling();
				log.debug(
					"Bank frame surface id={} index={} type={} sprite={} tiling={} opacity={} color=#{}, filled={}",
					surface.getId(),
					surface.getIndex(),
					surface.getType(),
					spriteId,
					textureTiling,
					surface.getOpacity(),
					String.format("%06X", surface.getTextColor() & 0xFFFFFF),
					surface.isFilled());
			}

			if (texture == null && surfaceColor == null)
			{
				if (++bankSurfaceLookupAttempts < BANK_SURFACE_LOOKUP_ATTEMPTS)
				{
					return;
				}
				texture = spriteManager.getSprite(SpriteID.TEX_BROWN, 0);
				surfaceOpacity = 1f;
				textureTiling = true;
				log.debug("Falling back to the generic brown bank texture");
			}
		}

		BankPanelAssets loadedAssets = new BankPanelAssets(
			texture,
			surfaceColor,
			surfaceOpacity,
			textureTiling,
			spriteManager.getSprite(selectedTheme.topSpriteId, 0),
			spriteManager.getSprite(selectedTheme.leftSpriteId, 0),
			spriteManager.getSprite(selectedTheme.bottomSpriteId, 0),
			spriteManager.getSprite(selectedTheme.rightSpriteId, 0),
			spriteManager.getSprite(selectedTheme.topLeftSpriteId, 0),
			spriteManager.getSprite(selectedTheme.topRightSpriteId, 0),
			spriteManager.getSprite(selectedTheme.bottomLeftSpriteId, 0),
			spriteManager.getSprite(selectedTheme.bottomRightSpriteId, 0),
			selectedTheme.separatorSpriteId >= 0
				? spriteManager.getSprite(selectedTheme.separatorSpriteId, 0)
				: null,
			selectedTheme.separatorColor,
			selectedTheme.borderSize,
			selectedTheme.separatorSize);
		if (loadedAssets.isComplete() || !currentAssets.isComplete())
		{
			bankPanelAssets = loadedAssets;
		}
		if (loadedAssets.isComplete())
		{
			loadedPanelTheme = selectedTheme;
			log.debug("Loaded {} quick-access panel theme", selectedTheme);
		}
	}

	private Widget findBankSurfaceWidget(Widget frame, Rectangle bankBounds)
	{
		if (bankBounds.isEmpty())
		{
			return null;
		}

		Widget[] frameChildren = frame.getDynamicChildren();
		if (frameChildren != null
			&& frameChildren.length > 0
			&& frameChildren[0] != null
			&& !frameChildren[0].isSelfHidden()
			&& isBankSurfaceType(frameChildren[0]))
		{
			return frameChildren[0];
		}

		Set<Widget> visited = Collections.newSetFromMap(new IdentityHashMap<>());
		Widget surface = findBankSurfaceWidget(frame, bankBounds, visited, null);
		if (surface == null)
		{
			return null;
		}

		Rectangle visibleBounds = surface.getBounds().intersection(bankBounds);
		long minimumArea = (long) bankBounds.width * bankBounds.height / 4;
		return (long) visibleBounds.width * visibleBounds.height >= minimumArea
			? surface
			: null;
	}

	private Widget findBankSurfaceWidget(
		Widget current,
		Rectangle bankBounds,
		Set<Widget> visited,
		Widget best)
	{
		if (current == null || !visited.add(current))
		{
			return best;
		}

		if (isBankSurfaceCandidate(current)
			&& surfaceScore(current, bankBounds) > surfaceScore(best, bankBounds))
		{
			best = current;
		}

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
				best = findBankSurfaceWidget(child, bankBounds, visited, best);
			}
		}
		return best;
	}

	private boolean isBankSurfaceCandidate(Widget widget)
	{
		if (widget.isSelfHidden())
		{
			return false;
		}

		return widget.getOpacity() < 255 && isBankSurfaceType(widget);
	}

	private boolean isBankSurfaceType(Widget widget)
	{
		return (widget.getType() == WidgetType.RECTANGLE && widget.isFilled())
			|| (widget.getType() == WidgetType.GRAPHIC && widget.getSpriteId() >= 0);
	}

	private long surfaceScore(Widget widget, Rectangle bankBounds)
	{
		if (widget == null)
		{
			return -1L;
		}

		Rectangle bounds = widget.getBounds().intersection(bankBounds);
		if (bounds.isEmpty())
		{
			return -1L;
		}

		long area = (long) bounds.width * bounds.height;
		return area * 2 + (widget.getType() == WidgetType.RECTANGLE ? 1 : 0);
	}

	@Subscribe
	public void onPostMenuSort(PostMenuSort event)
	{
		if (client.isMenuOpen() || !overlay.isRendered())
		{
			return;
		}

		if (draggingPanel)
		{
			client.getMenu().setMenuEntries(new MenuEntry[0]);
			return;
		}

		Point mouse = canvasMousePoint();
		if (!overlay.contains(mouse))
		{
			return;
		}

		client.getMenu().setMenuEntries(new MenuEntry[0]);
		if (overlay.isPreviousSection(mouse))
		{
			if (hasMultipleSections())
			{
				createControlMenuEntry("Previous section", () -> cycleSection(-1));
			}
			return;
		}
		if (overlay.isNextSection(mouse))
		{
			if (hasMultipleSections())
			{
				createControlMenuEntry("Next section", () -> cycleSection(1));
			}
			return;
		}
		if (overlay.isAddSection(mouse))
		{
			createControlMenuEntry("New section", this::requestNewSection);
			return;
		}

		int visibleSlot = overlay.slotAt(mouse);
		if (visibleSlot >= 0)
		{
			addSlotMenu(visibleSlot);
			return;
		}

		if (overlay.isTitle(mouse))
		{
			addHeaderMenu();
		}
	}

	private void addSlotMenu(int visibleSlot)
	{
		int absoluteSlot = absoluteSlot(visibleSlot);
		QuickAccessData.PinnedItem pinnedItem = data.getItem(activeSection, absoluteSlot);
		if (pinnedItem == null)
		{
			return;
		}

		List<ResolvedItem> items = panelView.items;
		ResolvedItem resolved = visibleSlot < items.size() ? items.get(visibleSlot) : ResolvedItem.empty();
		String itemName = itemTarget(pinnedItem.itemId);
		createLocalMenuEntry(
			pinnedItem.matchVariations ? "Use exact item" : "Match",
			pinnedItem.matchVariations ? itemName : itemName + " variants",
			() -> toggleVariantMatching(absoluteSlot));

		if (data.sectionCount() > 1)
		{
			MenuEntry parent = client.getMenu().createMenuEntry(-1)
				.setOption("Move to section")
				.setTarget(itemName)
				.setType(MenuAction.RUNELITE);
			Menu submenu = parent.createSubMenu();
			for (int i = 0; i < data.sectionCount(); i++)
			{
				if (i == activeSection)
				{
					continue;
				}

				int targetSection = i;
				submenu.createMenuEntry(0)
					.setOption(sectionTarget(i))
					.setTarget(itemName)
					.setType(MenuAction.RUNELITE)
					.onClick(entry -> movePinnedItem(absoluteSlot, targetSection));
			}
		}

		if (resolved.isAvailable())
		{
			addBankInformationMenuEntries(resolved);
			createLocalMenuEntry("Remove", itemName, () -> removePinnedItem(absoluteSlot));
			addVariantWithdrawMenu(pinnedItem, itemName);
			addWithdrawMenuEntries(resolved);
		}
		else
		{
			createLocalMenuEntry("Remove", itemName, () -> removePinnedItem(absoluteSlot));
		}
	}

	private void addBankInformationMenuEntries(ResolvedItem item)
	{
		String target = itemTarget(item.itemId);
		addBankMenuAction("Examine", target, item, BANK_ACTION_EXAMINE);
		if (client.getVarbitValue(VarbitID.BANK_LEAVEPLACEHOLDERS) == 0)
		{
			addBankMenuAction("Placeholder", target, item, BANK_ACTION_PLACEHOLDER);
		}
	}

	private void addWithdrawMenuEntries(ResolvedItem item)
	{
		String target = itemTarget(item.itemId);
		int requestedQuantity = client.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY);
		addBankMenuAction("Withdraw-All-but-1", target, item, BANK_ACTION_WITHDRAW_ALL_BUT_ONE);
		addBankMenuAction("Withdraw-All", target, item, BANK_ACTION_WITHDRAW_ALL);
		addBankMenuAction("Withdraw-X", target, item, BANK_ACTION_WITHDRAW_X);
		if (requestedQuantity > 0)
		{
			addBankMenuAction(
				"Withdraw-" + requestedQuantity,
				target,
				item,
				BANK_ACTION_REQUESTED_QUANTITY);
		}
		addBankMenuAction("Withdraw-10", target, item, BANK_ACTION_WITHDRAW_TEN);
		addBankMenuAction("Withdraw-5", target, item, BANK_ACTION_WITHDRAW_FIVE);
		addBankMenuAction(
			"Withdraw-1",
			target,
			item,
			withdrawOneActionIndex(client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE)));
	}

	private void addVariantWithdrawMenu(QuickAccessData.PinnedItem pinnedItem, String target)
	{
		if (!pinnedItem.matchVariations)
		{
			return;
		}

		List<BankEntry> variants = availableBankVariants(pinnedItem.itemId);
		if (variants.size() < 2)
		{
			return;
		}

		MenuEntry parent = client.getMenu().createMenuEntry(-1)
			.setOption("Withdraw variant")
			.setTarget(target)
			.setType(MenuAction.RUNELITE);
		Menu submenu = parent.createSubMenu();
		for (BankEntry variant : variants)
		{
			configureBankMenuAction(
				submenu.createMenuEntry(0),
				"Withdraw-1",
				itemTarget(variant.itemId),
				variant.itemId,
				variant.index,
				withdrawOneActionIndex(client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE)));
		}
	}

	private List<BankEntry> availableBankVariants(int itemId)
	{
		List<BankEntry> family = bankSnapshot.families.get(ItemVariationMapping.map(itemId));
		if (family == null || family.isEmpty())
		{
			return Collections.emptyList();
		}

		List<BankEntry> variants = new ArrayList<>(family);
		variants.sort(Comparator
			.comparingInt((BankEntry entry) -> variantNumber(entry.itemId))
			.reversed()
			.thenComparingInt(entry -> entry.index));
		return variants;
	}

	private void addBankMenuAction(String option, String target, ResolvedItem item, int actionIndex)
	{
		configureBankMenuAction(
			client.getMenu().createMenuEntry(-1),
			option,
			target,
			item.itemId,
			item.bankIndex,
			actionIndex);
	}

	private MenuEntry configureBankMenuAction(
		MenuEntry entry,
		String option,
		String target,
		int itemId,
		int bankIndex,
		int actionIndex)
	{
		MenuAction actionType = bankActionType(actionIndex);
		return entry
			.setOption(option)
			.setTarget(target)
			.setType(MenuAction.RUNELITE)
			.setIdentifier(actionIndex + 1)
			.setParam0(bankIndex)
			.setParam1(InterfaceID.Bankmain.ITEMS)
			.setItemId(itemId)
			.onClick(clicked -> executeBankMenuAction(
				itemId,
				option,
				target,
				actionIndex,
				actionType));
	}

	static int withdrawOneActionIndex(int bankQuantityType)
	{
		return bankQuantityType == 0
			? BANK_ACTION_DEFAULT_QUANTITY
			: BANK_ACTION_WITHDRAW_ONE;
	}

	static int defaultWithdrawQuantity(int bankQuantityType, int requestedQuantity, int availableQuantity)
	{
		switch (bankQuantityType)
		{
			case 1:
				return 5;
			case 2:
				return 10;
			case 3:
				return Math.max(1, requestedQuantity);
			case 4:
				return Math.max(1, availableQuantity);
			case 0:
			default:
				return 1;
		}
	}

	static String defaultWithdrawOption(int bankQuantityType, int requestedQuantity)
	{
		return bankQuantityType == 4
			? "Withdraw-All"
			: "Withdraw-" + defaultWithdrawQuantity(bankQuantityType, requestedQuantity, 1);
	}

	private static MenuAction bankActionType(int actionIndex)
	{
		return actionIndex < BANK_ACTION_WITHDRAW_X
			? MenuAction.CC_OP
			: MenuAction.CC_OP_LOW_PRIORITY;
	}

	private boolean executeBankMenuAction(
		int itemId,
		String option,
		String target,
		int actionIndex,
		MenuAction actionType)
	{
		if (!isBankOpen())
		{
			return false;
		}

		BankEntry current = snapshotBank().exact.get(itemId);
		if (current == null)
		{
			log.debug("Skipped {} for unavailable bank item {}", option, itemId);
			return false;
		}

		client.menuAction(
			current.index,
			InterfaceID.Bankmain.ITEMS,
			actionType,
			actionIndex + 1,
			itemId,
			option,
			target);
		return true;
	}

	private String itemTarget(int itemId)
	{
		return "<col=ff9040>"
			+ Text.escapeJagex(client.getItemDefinition(itemId).getName())
			+ "</col>";
	}

	private String sectionTarget(int sectionIndex)
	{
		QuickAccessData.Section section = data.getSection(sectionIndex);
		return coloredText(section.name, new Color(section.titleColor));
	}

	private String coloredText(String text, Color color)
	{
		return ColorUtil.wrapWithColorTag(Text.escapeJagex(text), color);
	}

	private void withdrawDefaultQuantity(int absoluteSlot)
	{
		int section = activeSection;
		clientThread.invokeLater(() ->
		{
			QuickAccessData.PinnedItem pinnedItem = getPinnedItem(section, absoluteSlot);
			if (pinnedItem == null)
			{
				return;
			}

			if (pinnedItem.matchVariations)
			{
				BankSnapshot predictedBank = getPredictedVariantBank();
				ResolvedItem item = resolvePinnedItem(pinnedItem, predictedBank);
				int predictedQuantity = defaultWithdrawQuantity(
					client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE),
					client.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY),
					item.quantity);
				if (executeDefaultWithdraw(item))
				{
					predictedBank.removeQuantity(item.itemId, predictedQuantity);
				}
				return;
			}

			executeDefaultWithdraw(resolvePinnedItem(pinnedItem, snapshotBank()));
		});
	}

	private BankSnapshot getPredictedVariantBank()
	{
		if (predictedVariantBank == null || predictedVariantBankTick != gameTick)
		{
			predictedVariantBank = snapshotBank();
			predictedVariantBankTick = gameTick;
		}
		return predictedVariantBank;
	}

	private void invalidatePredictedVariantBank()
	{
		predictedVariantBank = null;
		predictedVariantBankTick = -1;
	}

	private boolean executeDefaultWithdraw(ResolvedItem item)
	{
		if (!isBankOpen() || item == null || !item.isAvailable())
		{
			return false;
		}

		int quantityType = client.getVarbitValue(VarbitID.BANK_QUANTITY_TYPE);
		String option = defaultWithdrawOption(
			quantityType,
			client.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY));
		return executeBankMenuAction(
			item.itemId,
			option,
			itemTarget(item.itemId),
			BANK_ACTION_DEFAULT_QUANTITY,
			MenuAction.CC_OP);
	}

	private QuickAccessData.PinnedItem getPinnedItem(int section, int absoluteSlot)
	{
		if (section < 0 || section >= data.sectionCount())
		{
			return null;
		}

		return data.getItem(section, absoluteSlot);
	}

	private void addHeaderMenu()
	{
		String sectionName = sectionTarget(activeSection);
		String deleteOption = data.sectionCount() == 1 ? "Clear" : "Delete";
		createHeaderMenuEntry(deleteOption, sectionName, this::requestDeleteSection);
		createHeaderMenuEntry("New section", "", this::requestNewSection);
		addSectionColorMenu(sectionName);
		createHeaderMenuEntry("Rename", sectionName, this::requestRenameSection);
	}

	private void addSectionColorMenu(String sectionName)
	{
		MenuEntry parent = client.getMenu().createMenuEntry(-1)
			.setOption("Color")
			.setTarget(sectionName)
			.setType(MenuAction.RUNELITE);
		Menu submenu = parent.createSubMenu();
		String name = data.getSection(activeSection).name;
		for (SectionColor color : SectionColor.values())
		{
			submenu.createMenuEntry(0)
				.setOption(color.getDisplayName())
				.setTarget(coloredText(name, color.getColor()))
				.setType(MenuAction.RUNELITE)
				.onClick(entry -> setActiveSectionColor(color));
		}
		submenu.createMenuEntry(0)
			.setOption("Custom color")
			.setTarget(sectionName)
			.setType(MenuAction.RUNELITE)
			.onClick(entry -> requestCustomSectionColor());
	}

	private void createLocalMenuEntry(String option, String target, Runnable callback)
	{
		client.getMenu().createMenuEntry(-1)
			.setOption(option)
			.setTarget(target)
			.setType(MenuAction.RUNELITE)
			.onClick(entry -> callback.run());
	}

	private void createControlMenuEntry(String option, Runnable callback)
	{
		client.getMenu().createMenuEntry(-1)
			.setOption(option)
			.setTarget("")
			.setType(MenuAction.RUNELITE)
			.onClick(entry -> callback.run());
	}

	private void createHeaderMenuEntry(String option, String target, Runnable callback)
	{
		client.getMenu().createMenuEntry(-1)
			.setOption(option)
			.setTarget(target)
			.setType(MenuAction.RUNELITE)
			.onClick(entry -> callback.run());
	}

	private void setActiveSectionColor(SectionColor color)
	{
		setSectionColor(data.getSection(activeSection), color.getColor());
	}

	private void requestCustomSectionColor()
	{
		QuickAccessData.Section section = data.getSection(activeSection);
		Color previousColor = new Color(section.titleColor);
		String sectionName = section.name;
		SwingUtilities.invokeLater(() ->
		{
			RuneliteColorPicker colorPicker = colorPickerManager.create(
				client,
				previousColor,
				"Section color - " + sectionName,
				true);
			colorPicker.setOnClose(color ->
				clientThread.invokeLater(() -> setSectionColor(section, color)));
			colorPicker.setVisible(true);
		});
	}

	private void setSectionColor(QuickAccessData.Section section, Color color)
	{
		int sectionIndex = data.sections.indexOf(section);
		if (sectionIndex < 0)
		{
			return;
		}

		data.setSectionTitleColor(sectionIndex, color.getRGB());
		saveData();
		markViewDirty();
	}

	private void toggleVariantMatching(int absoluteSlot)
	{
		QuickAccessData.PinnedItem item = data.getItem(activeSection, absoluteSlot);
		if (item == null)
		{
			return;
		}

		item.matchVariations = !item.matchVariations;
		saveData();
		markViewDirty();
	}

	private void removePinnedItem(int absoluteSlot)
	{
		data.removeItem(activeSection, absoluteSlot);
		page = clampPage(page);
		saveData();
		markViewDirty();
	}

	private void movePinnedItem(int absoluteSlot, int targetSection)
	{
		data.moveItem(activeSection, absoluteSlot, targetSection);
		page = clampPage(page);
		saveData();
		markViewDirty();
	}

	private void requestNewSection()
	{
		chatboxPanelManager.openTextInput("New quick-access section")
			.value("")
			.onDone(value ->
			{
				String cleanedName = sanitizeSectionName(value);
				if (cleanedName.isEmpty())
				{
					return;
				}

				String name = uniqueSectionName(cleanedName, -1);
				activeSection = data.createSection(name);
				page = 0;
				saveActiveSection();
				saveData();
				markViewDirty();
			})
			.build();
	}

	private void requestRenameSection()
	{
		String currentName = data.getSection(activeSection).name;
		chatboxPanelManager.openTextInput("Rename quick-access section")
			.value(currentName)
			.onDone(value ->
			{
				data.renameSection(activeSection, uniqueSectionName(cleanSectionName(value), activeSection));
				saveData();
				markViewDirty();
			})
			.build();
	}

	private void requestDeleteSection()
	{
		String sectionName = data.getSection(activeSection).name;
		String action = data.sectionCount() == 1 ? "Clear" : "Delete";
		chatboxPanelManager.openTextMenuInput(action + " " + sectionName + "?")
			.option("1. " + action, this::deleteActiveSection)
			.option("2. Cancel", () -> { })
			.build();
	}

	private void deleteActiveSection()
	{
		data.deleteSection(activeSection);
		activeSection = clampSection(activeSection);
		page = 0;
		saveActiveSection();
		saveData();
		markViewDirty();
	}

	private String cleanSectionName(String value)
	{
		String cleaned = sanitizeSectionName(value);
		return cleaned.isEmpty() ? "Section" : cleaned;
	}

	private String sanitizeSectionName(String value)
	{
		String cleaned = Text.removeTags(value == null ? "" : value)
			.replace('\r', ' ')
			.replace('\n', ' ')
			.trim()
			.replaceAll("\\s+", " ");
		return cleaned.length() <= MAX_SECTION_NAME_LENGTH
			? cleaned
			: cleaned.substring(0, MAX_SECTION_NAME_LENGTH).trim();
	}

	private String uniqueSectionName(String requested, int ignoredSection)
	{
		String base = requested;
		String candidate = base;
		int suffix = 2;
		while (sectionNameExists(candidate, ignoredSection))
		{
			String suffixText = " " + suffix++;
			int maxBaseLength = Math.max(1, MAX_SECTION_NAME_LENGTH - suffixText.length());
			candidate = base.substring(0, Math.min(base.length(), maxBaseLength)).trim() + suffixText;
		}
		return candidate;
	}

	private boolean sectionNameExists(String name, int ignoredSection)
	{
		for (int i = 0; i < data.sectionCount(); i++)
		{
			if (i != ignoredSection && data.getSection(i).name.equalsIgnoreCase(name))
			{
				return true;
			}
		}
		return false;
	}

	private void loadData(String value)
	{
		String source = valueOrEmpty(value);
		QuickAccessData loaded = null;
		if (!source.isEmpty())
		{
			try
			{
				loaded = gson.fromJson(source, QuickAccessData.class);
			}
			catch (RuntimeException ex)
			{
				log.debug("Unable to load quick-access data", ex);
			}
		}

		data = loaded == null ? new QuickAccessData() : loaded;
		boolean migrated = data.version < QuickAccessData.CURRENT_VERSION;
		data.normalize(config.columns());
		if (migrated && loaded != null)
		{
			serializedData = gson.toJson(data);
			configManager.setConfiguration(BankShelfConfig.GROUP, PANEL_DATA_KEY, serializedData);
		}
		else
		{
			serializedData = source;
		}
		placeholderRepairPending = true;
	}

	private void repairPinnedPlaceholders()
	{
		placeholderRepairPending = false;
		if (!canonicalizePinnedPlaceholders())
		{
			return;
		}

		saveData();
		markViewDirty();
		log.debug("Repaired placeholder item IDs in saved quick-access data");
	}

	private boolean canonicalizePinnedPlaceholders()
	{
		boolean changed = false;
		for (QuickAccessData.Section section : data.sections)
		{
			for (QuickAccessData.PinnedItem item : section.items)
			{
				if (item == null || !isPinnableBankItem(item.itemId))
				{
					continue;
				}

				int canonicalItemId = bankPinItemId(item.itemId);
				if (canonicalItemId != item.itemId)
				{
					item.itemId = canonicalItemId;
					changed = true;
				}
			}
		}
		return changed;
	}

	private void saveData()
	{
		data.normalize();
		serializedData = gson.toJson(data);
		configManager.setConfiguration(BankShelfConfig.GROUP, PANEL_DATA_KEY, serializedData);
	}

	private void saveActiveSection()
	{
		configManager.setConfiguration(BankShelfConfig.GROUP, ACTIVE_SECTION_KEY, activeSection);
	}

	private void markViewDirty()
	{
		bankDirty = true;
	}

	private void refreshVisibleItems()
	{
		activeSection = clampSection(activeSection);
		int columns = Math.max(1, Math.min(QuickAccessData.GRID_COLUMNS, config.columns()));
		int rows = Math.max(1, config.rows());
		int pageCount = data.pageCount(activeSection, rows);
		page = Math.max(0, Math.min(pageCount - 1, page));
		int capacity = columns * rows;
		BankSnapshot bank = snapshotBank();
		bankSnapshot = bank;
		List<ResolvedItem> resolved = new ArrayList<>(capacity);
		for (int i = 0; i < capacity; i++)
		{
			int absoluteSlot = QuickAccessData.visibleSlotToAbsolute(i, page, rows, columns);
			QuickAccessData.PinnedItem item = data.getItem(activeSection, absoluteSlot);
			resolved.add(item == null ? ResolvedItem.empty() : resolvePinnedItem(item, bank));
		}

		panelView = new PanelView(
			panelGeometry(
				columns,
				rows,
				config.slotSpacingX(),
				config.slotSpacingY(),
				config.slotPadding(),
				config.contentPadding()),
			columns,
			rows,
			pageCount,
			resolved);
		bankDirty = false;
	}

	private PanelGeometry panelGeometry(
		int columns,
		int rows,
		int spacingX,
		int spacingY,
		int slotPadding,
		int contentPadding)
	{
		if (layoutGeometry == null
			|| layoutColumns != columns
			|| layoutRows != rows
			|| layoutSpacingX != spacingX
			|| layoutSpacingY != spacingY
			|| layoutSlotPadding != slotPadding
			|| layoutContentPadding != contentPadding)
		{
			layoutGeometry = PanelGeometry.create(
				columns,
				rows,
				spacingX,
				spacingY,
				slotPadding,
				contentPadding);
			layoutColumns = columns;
			layoutRows = rows;
			layoutSpacingX = spacingX;
			layoutSpacingY = spacingY;
			layoutSlotPadding = slotPadding;
			layoutContentPadding = contentPadding;
		}
		return layoutGeometry;
	}

	private BankSnapshot snapshotBank()
	{
		return snapshotBank(client.getItemContainer(InventoryID.BANK));
	}

	private BankSnapshot snapshotBank(ItemContainer bank)
	{
		if (bank == null)
		{
			return BankSnapshot.empty();
		}

		Map<Integer, BankEntry> exact = new LinkedHashMap<>();
		Map<Integer, List<BankEntry>> families = new HashMap<>();
		Item[] items = bank.getItems();
		for (int i = 0; i < items.length; i++)
		{
			Item item = items[i];
			if (item == null
				|| !isPinnableBankItem(item.getId())
				|| item.getQuantity() <= 0
				|| isPlaceholderItemId(item.getId()))
			{
				continue;
			}

			BankEntry entry = new BankEntry(item.getId(), item.getQuantity(), i);
			exact.putIfAbsent(entry.itemId, entry);
			int family = ItemVariationMapping.map(entry.itemId);
			families.computeIfAbsent(family, ignored -> new ArrayList<>()).add(entry);
		}
		return new BankSnapshot(exact, families);
	}

	private ResolvedItem resolvePinnedItem(QuickAccessData.PinnedItem pinnedItem, BankSnapshot bank)
	{
		BankEntry exact = bank.exact.get(pinnedItem.itemId);
		if (!pinnedItem.matchVariations)
		{
			return exact == null
				? ResolvedItem.missing(pinnedItem)
				: ResolvedItem.available(pinnedItem, exact.itemId, exact.quantity, exact.index);
		}

		List<BankEntry> candidates = bank.families.get(ItemVariationMapping.map(pinnedItem.itemId));
		if (candidates == null || candidates.isEmpty())
		{
			return ResolvedItem.missing(pinnedItem);
		}

		BankEntry selected;
		switch (config.variantOrder())
		{
			case PINNED_ITEM:
				selected = exact == null ? candidates.get(0) : exact;
				break;
			case HIGHEST_CHARGES:
				selected = Collections.max(candidates, Comparator
					.comparingInt(this::highestVariantNumber)
					.thenComparingInt(entry -> -entry.index));
				break;
			case LOWEST_CHARGES:
			default:
				selected = Collections.min(candidates, Comparator
					.comparingInt(this::lowestVariantNumber)
					.thenComparingInt(entry -> entry.index));
				break;
		}

		return ResolvedItem.available(pinnedItem, selected.itemId, selected.quantity, selected.index);
	}

	private int lowestVariantNumber(BankEntry entry)
	{
		int value = variantNumber(entry.itemId);
		return value < 0 ? Integer.MAX_VALUE : value;
	}

	private int highestVariantNumber(BankEntry entry)
	{
		return variantNumber(entry.itemId);
	}

	private int variantNumber(int itemId)
	{
		return variantNumbers.computeIfAbsent(itemId, id ->
		{
			String name = Text.removeTags(client.getItemDefinition(id).getName()).trim();
			Matcher matcher = VARIANT_NUMBER.matcher(name);
			if (!matcher.find())
			{
				return -1;
			}
			try
			{
				return Integer.parseInt(matcher.group(1));
			}
			catch (NumberFormatException ex)
			{
				return -1;
			}
		});
	}

	private void trackDraggedBankItem()
	{
		if (!client.isDraggingWidget())
		{
			clearDraggedBankItem();
			restoreSuppressedBankDragWidget();
			return;
		}

		Widget dragged = client.getDraggedWidget();
		if (dragged == null || dragged.getId() != InterfaceID.Bankmain.ITEMS)
		{
			clearDraggedBankItem();
			restoreSuppressedBankDragWidget();
			return;
		}

		int widgetItemId = dragged.getItemId();
		if (!isPinnableBankItem(widgetItemId))
		{
			clearDraggedBankItem();
			restoreSuppressedBankDragWidget();
			return;
		}

		int canonicalItemId = bankPinItemId(widgetItemId);
		if (!isPinnableBankItem(canonicalItemId))
		{
			clearDraggedBankItem();
			restoreSuppressedBankDragWidget();
			return;
		}

		draggedBankItemId = canonicalItemId;
		draggedBankItemQuantity = bankDragQuantity(widgetItemId);
		draggedBankItemOverPanel = overlay.contains(canvasMousePoint());
		if (draggedBankItemOverPanel)
		{
			client.setDraggedOnWidget(null);
			suppressBankDragWidget(dragged);
		}
		else
		{
			restoreSuppressedBankDragWidget();
		}
	}

	private int bankDragQuantity(int widgetItemId)
	{
		if (isPlaceholderItemId(widgetItemId))
		{
			return 0;
		}

		ItemContainer bank = client.getItemContainer(InventoryID.BANK);
		return bank == null ? 0 : Math.max(0, bank.count(widgetItemId));
	}

	private boolean isPlaceholderItemId(int itemId)
	{
		return itemId > 0 && client.getItemDefinition(itemId).getPlaceholderTemplateId() >= 0;
	}

	private int bankPinItemId(int itemId)
	{
		return canonicalBankPinItemId(
			itemId,
			client.getItemDefinition(itemId).getPlaceholderTemplateId(),
			client.getItemDefinition(itemId).getPlaceholderId());
	}

	static int canonicalBankPinItemId(int itemId, int placeholderTemplateId, int placeholderItemId)
	{
		return placeholderTemplateId >= 0 && isPinnableBankItem(placeholderItemId)
			? placeholderItemId
			: itemId;
	}

	private void suppressBankDragWidget(Widget widget)
	{
		if (suppressedBankDragWidget != widget)
		{
			restoreSuppressedBankDragWidget();
			suppressedBankDragWidget = widget;
			suppressedBankDragWidgetOpacity = widget.getOpacity();
		}
		widget.setOpacity(255);
		widget.setOnDragListener((Object[]) null);
	}

	private void restoreSuppressedBankDragWidget()
	{
		Widget widget = suppressedBankDragWidget;
		if (widget == null)
		{
			return;
		}

		if (widget.getOpacity() == 255)
		{
			widget.setOpacity(suppressedBankDragWidgetOpacity);
		}
		widget.setOnDragListener(bankDragScrollListener());
		suppressedBankDragWidget = null;
		suppressedBankDragWidgetOpacity = 0;
	}

	static Object[] bankDragScrollListener()
	{
		return new Object[]{
			ScriptID.BANKMAIN_DRAGSCROLL,
			ScriptEvent.WIDGET_ID,
			ScriptEvent.WIDGET_INDEX,
			ScriptEvent.MOUSE_X,
			ScriptEvent.MOUSE_Y,
			InterfaceID.Bankmain.SCROLLBAR,
			0
		};
	}

	private void clearDraggedBankItem()
	{
		draggedBankItemId = -1;
		draggedBankItemQuantity = 0;
		draggedBankItemOverPanel = false;
	}

	private void updateBankDropBlocker()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		Rectangle panel = overlay.getPanelBounds();
		if (bank == null || bank.isHidden())
		{
			clearBankDropBlocker();
			return;
		}

		if (bankDropBlocker != null
			&& (bankDropBlockerParent != bank
				|| !isAttachedDynamicChild(bank, bankDropBlocker)))
		{
			clearBankDropBlocker();
		}

		if (panel.isEmpty())
		{
			hideBankDropBlocker();
			return;
		}

		Rectangle bankBounds = bank.getBounds();
		Rectangle overlap = panel.intersection(bankBounds);
		if (overlap.isEmpty())
		{
			hideBankDropBlocker();
			return;
		}

		if (bankDropBlocker == null)
		{
			bankDropBlocker = bank.createChild(WidgetType.LAYER);
			bankDropBlockerParent = bank;
			bankDropBlocker
				.setXPositionMode(WidgetPositionMode.ABSOLUTE_LEFT)
				.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP)
				.setWidthMode(WidgetSizeMode.ABSOLUTE)
				.setHeightMode(WidgetSizeMode.ABSOLUTE);
			bankDropBlocker.setNoClickThrough(true);
			bankDropBlocker.setNoScrollThrough(true);
		}

		bankDropBlocker
			.setOriginalX(overlap.x - bankBounds.x)
			.setOriginalY(overlap.y - bankBounds.y)
			.setOriginalWidth(overlap.width)
			.setOriginalHeight(overlap.height)
			.setHidden(false);
		bankDropBlocker.revalidate();
	}

	private boolean isAttachedDynamicChild(Widget parent, Widget child)
	{
		Widget[] children = parent.getDynamicChildren();
		if (children == null)
		{
			return false;
		}

		for (Widget candidate : children)
		{
			if (candidate == child)
			{
				return true;
			}
		}
		return false;
	}

	private void hideBankDropBlocker()
	{
		if (bankDropBlocker != null)
		{
			bankDropBlocker.setHidden(true);
		}
	}

	private void clearBankDropBlocker()
	{
		if (bankDropBlocker != null)
		{
			bankDropBlocker.setHidden(true);
			bankDropBlocker.setNoClickThrough(false);
			bankDropBlocker.setNoScrollThrough(false);
		}
		bankDropBlocker = null;
		bankDropBlockerParent = null;
	}

	static boolean isPinnableBankItem(int itemId)
	{
		return itemId > 0 && itemId != ItemID.BANK_FILLER;
	}

	private void pinDraggedItem(int visibleSlot)
	{
		if (draggedBankItemId <= 0)
		{
			return;
		}

		boolean placed = data.placeItemWithinSlots(
			activeSection,
			absoluteSlot(visibleSlot),
			new QuickAccessData.PinnedItem(draggedBankItemId, config.matchVariantsByDefault()),
			config.placementMode(),
			visibleAbsoluteSlots());
		if (!placed)
		{
			log.debug(
				"Skipped inserting bank item {} because the visible grid has no available slot",
				draggedBankItemId);
			return;
		}
		saveData();
		markViewDirty();
	}

	private void cycleSection(int direction)
	{
		if (data.sectionCount() <= 1)
		{
			return;
		}

		activeSection = Math.floorMod(activeSection + direction, data.sectionCount());
		page = 0;
		saveActiveSection();
		markViewDirty();
	}

	private void changePage(int direction)
	{
		int next = Math.max(0, Math.min(getPageCount() - 1, page + direction));
		if (next != page)
		{
			page = next;
			markViewDirty();
		}
	}

	private int clampSection(int index)
	{
		return Math.max(0, Math.min(data.sectionCount() - 1, index));
	}

	private int clampPage(int candidate)
	{
		return clampPage(candidate, panelView.rows);
	}

	private int clampPage(int candidate, int visibleRows)
	{
		return Math.max(
			0,
			Math.min(data.pageCount(clampSection(activeSection), visibleRows) - 1, candidate));
	}

	private int absoluteSlot(int visibleSlot)
	{
		PanelView view = panelView;
		return QuickAccessData.visibleSlotToAbsolute(
			visibleSlot,
			page,
			view.rows,
			view.columns);
	}

	private List<Integer> visibleAbsoluteSlots()
	{
		PanelView view = panelView;
		int visibleSlotCount = view.rows * view.columns;
		List<Integer> slots = new ArrayList<>(visibleSlotCount);
		for (int visibleSlot = 0; visibleSlot < visibleSlotCount; visibleSlot++)
		{
			slots.add(QuickAccessData.visibleSlotToAbsolute(
				visibleSlot,
				page,
				view.rows,
				view.columns));
		}
		return slots;
	}

	private Point canvasMousePoint()
	{
		Point pointer = pointerCanvas;
		if (pointer.x >= 0 && pointer.y >= 0)
		{
			return new Point(pointer);
		}
		net.runelite.api.Point mouse = client.getMouseCanvasPosition();
		return new Point(mouse.getX(), mouse.getY());
	}

	private int parseInt(String value, int fallback)
	{
		try
		{
			return Integer.parseInt(value);
		}
		catch (NumberFormatException ex)
		{
			return fallback;
		}
	}

	private String valueOrEmpty(String value)
	{
		return value == null ? "" : value;
	}

	private void migrateLegacyConfigGroup()
	{
		String prefix = LEGACY_CONFIG_GROUP + ".";
		List<String> legacyKeys = new ArrayList<>(configManager.getConfigurationKeys(prefix));
		int migrated = 0;
		for (String wholeKey : legacyKeys)
		{
			if (!wholeKey.startsWith(prefix) || wholeKey.length() <= prefix.length())
			{
				continue;
			}

			String key = wholeKey.substring(prefix.length());
			String value = configManager.getConfiguration(LEGACY_CONFIG_GROUP, key);
			if (value == null)
			{
				continue;
			}

			if (configManager.getConfiguration(BankShelfConfig.GROUP, key) == null)
			{
				configManager.setConfiguration(BankShelfConfig.GROUP, key, value);
				migrated++;
			}
			configManager.unsetConfiguration(LEGACY_CONFIG_GROUP, key);
		}

		if (migrated > 0)
		{
			log.debug("Migrated {} settings from {} to {}", migrated, LEGACY_CONFIG_GROUP, BankShelfConfig.GROUP);
		}
	}

	private void clearOverlayPreferences(String overlayName)
	{
		configManager.unsetConfiguration(
			RUNELITE_CONFIG_GROUP,
			overlayName + OVERLAY_LOCATION_SUFFIX);
		configManager.unsetConfiguration(
			RUNELITE_CONFIG_GROUP,
			overlayName + OVERLAY_SIZE_SUFFIX);
	}

	private void migrateSplitContentPadding()
	{
		String paddingValue = configManager.getConfiguration(
			BankShelfConfig.GROUP,
			CONTENT_PADDING_KEY);
		String horizontalValue = configManager.getConfiguration(
			BankShelfConfig.GROUP,
			LEGACY_CONTENT_PADDING_X_KEY);
		String verticalValue = configManager.getConfiguration(
			BankShelfConfig.GROUP,
			LEGACY_CONTENT_PADDING_Y_KEY);
		if (paddingValue == null && (horizontalValue != null || verticalValue != null))
		{
			int migratedPadding = verticalValue != null
				? parseInt(verticalValue, 7)
				: parseInt(horizontalValue, 13) - PanelGeometry.contentFrameInset();
			migratedPadding = Math.max(0, Math.min(24, migratedPadding));
			configManager.setConfiguration(
				BankShelfConfig.GROUP,
				CONTENT_PADDING_KEY,
				migratedPadding);
			log.debug("Migrated split content padding to one frame-aware value");
		}

		configManager.unsetConfiguration(
			BankShelfConfig.GROUP,
			LEGACY_CONTENT_PADDING_X_KEY);
		configManager.unsetConfiguration(
			BankShelfConfig.GROUP,
			LEGACY_CONTENT_PADDING_Y_KEY);
	}

	private void migrateCellSettings()
	{
		boolean migratedPadding = migrateConfigurationKey(LEGACY_CELL_PADDING_KEY, SLOT_PADDING_KEY);
		boolean migratedBackground = migrateConfigurationKey(LEGACY_CELL_BACKGROUND_KEY, SLOT_BACKGROUND_KEY);
		if (migratedPadding || migratedBackground)
		{
			log.debug("Migrated legacy cell styling settings to slot styling settings");
		}
	}

	private boolean migrateConfigurationKey(String legacyKey, String currentKey)
	{
		String legacyValue = configManager.getConfiguration(BankShelfConfig.GROUP, legacyKey);
		if (legacyValue == null)
		{
			return false;
		}

		if (configManager.getConfiguration(BankShelfConfig.GROUP, currentKey) == null)
		{
			configManager.setConfiguration(BankShelfConfig.GROUP, currentKey, legacyValue);
		}
		configManager.unsetConfiguration(BankShelfConfig.GROUP, legacyKey);
		return true;
	}

	void updateBankLayoutContext(Rectangle currentBankBounds, Rectangle currentMovementBounds)
	{
		if (currentBankBounds == null
			|| currentBankBounds.isEmpty()
			|| currentMovementBounds == null
			|| currentMovementBounds.isEmpty())
		{
			clearBankLayoutContext();
			return;
		}

		Rectangle bank = new Rectangle(currentBankBounds);
		if (!currentMovementBounds.equals(lastMovementBounds))
		{
			lastMovementBounds = new Rectangle(currentMovementBounds);
			log.debug("Quick-access permitted movement bounds updated to {}", lastMovementBounds);
		}

		if (!panelLocationInitialized)
		{
			if (legacyPanelOffset != null)
			{
				panelLocation = PanelGeometry.locationFromAnchor(bank, legacyPanelOffset);
			}
			else if (legacyPanelAbsoluteLocation != null)
			{
				panelLocation = new Point(legacyPanelAbsoluteLocation);
			}
			else
			{
				panelLocation = new Point(
					bank.x + bank.width + DEFAULT_PANEL_GAP,
					bank.y);
			}
			panelLocationInitialized = true;
			legacyPanelOffset = null;
			legacyPanelAbsoluteLocation = null;
			savePanelLocation();
		}
	}

	void clearBankLayoutContext()
	{
		lastMovementBounds = new Rectangle();
		overlay.clearBankLayoutContext();
	}

	private void setPanelAbsoluteLocation(Point absoluteLocation)
	{
		panelLocation = new Point(absoluteLocation);
	}

	private void savePanelLocation()
	{
		Point location = panelLocation;
		configManager.setConfiguration(
			BankShelfConfig.GROUP,
			PANEL_LOCATION_X_KEY,
			location.x);
		configManager.setConfiguration(
			BankShelfConfig.GROUP,
			PANEL_LOCATION_Y_KEY,
			location.y);
		configManager.setConfiguration(
			BankShelfConfig.GROUP,
			PANEL_LOCATION_INITIALIZED_KEY,
			true);
	}

	Point getPanelLocation()
	{
		return new Point(panelLocation);
	}

	boolean isBankOpen()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		return bank != null && !bank.isHidden() && client.getItemContainer(InventoryID.BANK) != null;
	}

	String getActiveSectionName()
	{
		return data.getSection(clampSection(activeSection)).name;
	}

	Color getActiveSectionColor()
	{
		return new Color(data.getSection(clampSection(activeSection)).titleColor);
	}

	int getPage()
	{
		return page;
	}

	int getPageCount()
	{
		return panelView.pageCount;
	}

	int getDraggedBankItemId()
	{
		return draggedBankItemId;
	}

	int getDraggedBankItemQuantity()
	{
		return draggedBankItemQuantity;
	}

	boolean isDraggingBankItemOverPanel()
	{
		return draggedBankItemOverPanel;
	}

	boolean isDraggingPanel()
	{
		return draggingPanel;
	}

	boolean isDraggingPanelItem()
	{
		return draggingPanelItem;
	}

	int getDraggedPanelSourceSlot()
	{
		return pressedPanelVisibleSlot;
	}

	ResolvedItem getDraggedPanelItem()
	{
		return draggedPanelItem;
	}

	Point getPointerCanvasPoint()
	{
		return new Point(pointerCanvas);
	}

	PanelView getPanelView()
	{
		return panelView;
	}

	int getActivatedPanelVisibleSlot()
	{
		int visibleSlot = activatedPanelVisibleSlot;
		return visibleSlot >= 0
			&& activeSection == activatedPanelSection
			&& page == activatedPanelPage
			&& (visibleSlot == pressedPanelVisibleSlot
				|| System.nanoTime() < activatedPanelUntilNanos)
			? visibleSlot
			: -1;
	}

	boolean hasMultipleSections()
	{
		return data.sectionCount() > 1;
	}

	BankPanelAssets getBankPanelAssets()
	{
		return bankPanelAssets;
	}

	BufferedImage getItemImage(int itemId, int quantity)
	{
		if (itemId <= 0)
		{
			return null;
		}

		int safeQuantity = Math.max(1, quantity);
		long key = ((long) itemId << 32) ^ (safeQuantity & 0xFFFFFFFFL);
		return itemImages.computeIfAbsent(
			key,
			ignored -> itemManager.getImage(itemId, safeQuantity, safeQuantity > 1));
	}

	private void activatePanelItemFeedback(int visibleSlot)
	{
		activatedPanelVisibleSlot = visibleSlot;
		activatedPanelSection = activeSection;
		activatedPanelPage = page;
		activatedPanelUntilNanos = System.nanoTime() + ITEM_ACTIVATION_FEEDBACK_NANOS;
	}

	@Override
	public MouseEvent mouseClicked(MouseEvent event)
	{
		updatePointer(event);
		if (contextMenuInteraction)
		{
			contextMenuInteraction = false;
			return event;
		}

		if (SwingUtilities.isLeftMouseButton(event) && overlay.contains(event.getPoint()))
		{
			event.consume();
		}
		return event;
	}

	@Override
	public MouseEvent mousePressed(MouseEvent event)
	{
		updatePointer(event);
		if (client.isMenuOpen())
		{
			contextMenuInteraction = true;
			return event;
		}
		contextMenuInteraction = false;
		if (!SwingUtilities.isLeftMouseButton(event))
		{
			return event;
		}

		if (!overlay.isRendered())
		{
			return event;
		}

		Point point = event.getPoint();
		if (!overlay.contains(point))
		{
			return event;
		}

		if (overlay.isTitle(point))
		{
			draggingPanel = true;
			clientThread.invokeLater(() -> client.getMenu().setMenuEntries(new MenuEntry[0]));
			Rectangle panelBounds = overlay.getPanelBounds();
			panelDragOffset = new Point(
				point.x - panelBounds.x,
				point.y - panelBounds.y);
		}
		else if (overlay.isPreviousSection(point))
		{
			cycleSection(-1);
		}
		else if (overlay.isNextSection(point))
		{
			cycleSection(1);
		}
		else if (overlay.isAddSection(point))
		{
			requestNewSection();
		}
		else
		{
			int visibleSlot = overlay.slotAt(point);
			QuickAccessData.PinnedItem pinnedItem = visibleSlot < 0
				? null
				: data.getItem(activeSection, absoluteSlot(visibleSlot));
			if (pinnedItem != null)
			{
				activatePanelItemFeedback(visibleSlot);
				pressedPanelVisibleSlot = visibleSlot;
				pressedPanelAbsoluteSlot = absoluteSlot(visibleSlot);
				pressedPanelPoint = new Point(point);
				List<ResolvedItem> items = panelView.items;
				draggedPanelItem = visibleSlot < items.size()
					? items.get(visibleSlot)
					: ResolvedItem.missing(pinnedItem);
			}
		}

		event.consume();
		return event;
	}

	@Override
	public MouseEvent mouseReleased(MouseEvent event)
	{
		updatePointer(event);
		if (contextMenuInteraction || client.isMenuOpen())
		{
			return event;
		}

		if (draggingPanel && SwingUtilities.isLeftMouseButton(event))
		{
			draggingPanel = false;
			savePanelLocation();
			event.consume();
			return event;
		}

		if (pressedPanelVisibleSlot >= 0 && SwingUtilities.isLeftMouseButton(event))
		{
			int releasedSlot = overlay.slotAt(event.getPoint());
			if (draggingPanelItem)
			{
				if (releasedSlot >= 0 && releasedSlot != pressedPanelVisibleSlot)
				{
					boolean moved = data.moveItemWithinSlots(
						activeSection,
						pressedPanelAbsoluteSlot,
						absoluteSlot(releasedSlot),
						config.placementMode(),
						visibleAbsoluteSlots());
					if (moved)
					{
						panelView = panelView.withPendingMoveSource(pressedPanelVisibleSlot);
						saveData();
						markViewDirty();
					}
				}
			}
			else if (releasedSlot == pressedPanelVisibleSlot && draggedPanelItem.isAvailable())
			{
				activatePanelItemFeedback(pressedPanelVisibleSlot);
				withdrawDefaultQuantity(pressedPanelAbsoluteSlot);
			}
			resetPanelItemPress();
			event.consume();
			return event;
		}

		int droppedItemId = draggedBankItemId;
		if (SwingUtilities.isLeftMouseButton(event)
			&& droppedItemId > 0
			&& overlay.isRendered()
			&& overlay.contains(event.getPoint()))
		{
			draggedBankItemId = droppedItemId;
			int visibleSlot = overlay.slotAt(event.getPoint());
			if (visibleSlot >= 0)
			{
				pinDraggedItem(visibleSlot);
			}
			client.setDraggedOnWidget(null);
			clearDraggedBankItem();
			return event;
		}

		clearDraggedBankItem();
		if (SwingUtilities.isLeftMouseButton(event) && overlay.contains(event.getPoint()))
		{
			event.consume();
		}
		return event;
	}

	@Override
	public MouseEvent mouseEntered(MouseEvent event)
	{
		updatePointer(event);
		return event;
	}

	@Override
	public MouseEvent mouseExited(MouseEvent event)
	{
		updatePointer(event);
		return event;
	}

	@Override
	public MouseEvent mouseDragged(MouseEvent event)
	{
		updatePointer(event);
		if (contextMenuInteraction || client.isMenuOpen())
		{
			return event;
		}

		if (draggedBankItemId > 0 && SwingUtilities.isLeftMouseButton(event))
		{
			draggedBankItemOverPanel = overlay.isRendered() && overlay.contains(event.getPoint());
		}

		if (draggingPanel && SwingUtilities.isLeftMouseButton(event))
		{
			Rectangle currentPanelBounds = overlay.getPanelBounds();
			Rectangle permittedBounds = overlay.getPermittedBounds();
			if (currentPanelBounds.isEmpty() || permittedBounds.isEmpty())
			{
				event.consume();
				return event;
			}
			Point target = PanelGeometry.dragLocation(
				currentPanelBounds,
				event.getPoint(),
				panelDragOffset,
				permittedBounds);
			setPanelAbsoluteLocation(target);
			event.consume();
			return event;
		}

		if (pressedPanelVisibleSlot >= 0 && SwingUtilities.isLeftMouseButton(event))
		{
			if (!draggingPanelItem && pressedPanelPoint.distance(event.getPoint()) >= 4.0)
			{
				draggingPanelItem = true;
			}
			event.consume();
		}
		return event;
	}

	@Override
	public MouseEvent mouseMoved(MouseEvent event)
	{
		updatePointer(event);
		return event;
	}

	@Override
	public MouseWheelEvent mouseWheelMoved(MouseWheelEvent event)
	{
		pointerCanvas = new Point(event.getPoint());
		if (!client.isMenuOpen() && overlay.isRendered() && overlay.contains(event.getPoint()))
		{
			int direction = event.getWheelRotation() > 0 ? 1 : event.getWheelRotation() < 0 ? -1 : 0;
			if (direction != 0)
			{
				changePage(direction);
			}
			event.consume();
		}
		return event;
	}

	private void updatePointer(MouseEvent event)
	{
		pointerCanvas = new Point(event.getPoint());
	}

	private void resetPanelItemPress()
	{
		pressedPanelVisibleSlot = -1;
		pressedPanelAbsoluteSlot = -1;
		pressedPanelPoint = new Point();
		draggingPanelItem = false;
		draggedPanelItem = ResolvedItem.empty();
	}

	private void resetMouseInteraction()
	{
		clearDraggedBankItem();
		restoreSuppressedBankDragWidget();
		draggingPanel = false;
		panelDragOffset = new Point();
		contextMenuInteraction = false;
		activatedPanelVisibleSlot = -1;
		activatedPanelSection = -1;
		activatedPanelPage = -1;
		activatedPanelUntilNanos = 0L;
		resetPanelItemPress();
	}

	private static final class BankEntry
	{
		private final int itemId;
		private int quantity;
		private final int index;

		private BankEntry(int itemId, int quantity, int index)
		{
			this.itemId = itemId;
			this.quantity = quantity;
			this.index = index;
		}
	}

	private static final class BankSnapshot
	{
		private final Map<Integer, BankEntry> exact;
		private final Map<Integer, List<BankEntry>> families;

		private BankSnapshot(Map<Integer, BankEntry> exact, Map<Integer, List<BankEntry>> families)
		{
			this.exact = exact;
			this.families = families;
		}

		private static BankSnapshot empty()
		{
			return new BankSnapshot(Collections.emptyMap(), Collections.emptyMap());
		}

		private void removeQuantity(int itemId, int quantity)
		{
			BankEntry entry = exact.get(itemId);
			if (entry == null)
			{
				return;
			}

			int safeQuantity = Math.max(1, quantity);
			if (entry.quantity > safeQuantity)
			{
				entry.quantity -= safeQuantity;
				return;
			}

			exact.remove(itemId);
			List<BankEntry> family = families.get(ItemVariationMapping.map(itemId));
			if (family != null)
			{
				family.remove(entry);
			}
		}
	}
}
