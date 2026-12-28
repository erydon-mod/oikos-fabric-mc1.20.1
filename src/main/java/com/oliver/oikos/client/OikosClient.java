package com.oliver.oikos.client;

import com.oliver.oikos.BookBinding;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.CofferedCeilingBlock;
import com.oliver.oikos.ChairBlock;
import com.oliver.oikos.TableBlock;
import com.oliver.oikos.HingeMotion;
import com.oliver.oikos.LightFixture;
import com.oliver.oikos.Oikos;
import com.oliver.oikos.PanellingBlock;
import com.oliver.oikos.ShallowStairsBlock;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.StairsBlock;
import net.minecraft.client.render.block.BlockModels;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class OikosClient implements ClientModInitializer {
    private static final Identifier PULL = new Identifier(Oikos.MOD_ID, "block/door_pull");

    @Override
    public void onInitializeClient() {
        // Sodium without Indium chooses the pass per block, before it sees any quads.
        Oikos.INLAID.values().forEach(floor ->
                BlockRenderLayerMap.INSTANCE.putBlock(floor.block(), RenderLayer.getCutoutMipped()));
        ModelLoadingPlugin.register(OikosClient::registerModels);
        ClientTickEvents.START_WORLD_TICK.register(world -> HingeMotion.advance());
        DoorAnimations.register();
        PictureLighting.register();
        SwitchScreen.register();
    }

    // Without a renderer service, use Fabric API's bundled Indigo solely
    // as a mesh builder. Sodium still performs all lighting and rendering.
    static Renderer meshRenderer() {
        Renderer active = RendererAccess.INSTANCE.getRenderer();
        return active != null ? active : IndigoRenderer.INSTANCE;
    }

    private static void registerModels(ModelLoadingPlugin.Context context) {
        var models = new Models(meshRenderer());
        context.addModels(PULL);
        for (var coffer : Oikos.COFFERS) {
            for (var mount : CofferedCeilingBlock.Mount.values()) {
                if (mount != CofferedCeilingBlock.Mount.NONE) context.addModels(CofferModel.part(coffer, mount));
            }
        }
        for (BookBinding binding : BookBinding.values()) {
            for (int i = 0; i < Synapheia.LAYOUTS; i++) {
                context.addModels(bookId(binding, i), jointId(binding, i, "left"), jointId(binding, i, "right"));
            }
            context.addModels(jointId(binding, Synapheia.LAYOUTS, "left"),
                    jointId(binding, Synapheia.LAYOUTS, "right"));
        }
        context.modifyModelAfterBake().register((model, bake) -> {
            if (model == null || !(bake.id() instanceof ModelIdentifier id)
                    || !Oikos.MOD_ID.equals(id.getNamespace())) {
                return model;
            }
            return models.wrap(model, id, bake.baker(), bake.textureGetter());
        });
    }

    // Scoped to one resource reload. Books depend on the binding and direction.
    // All 36 wood tiles and their projected boards are shared across bindings.
    static final class Models {
        private record Style(String wood, BookBinding binding) {}
        private record Books(BookBinding binding, Direction facing) {}
        private enum Form { SHELF, CLOSED, OPEN }
        private record Boards(String wood, Direction facing, Form form) {}
        private record Case(Style style, Direction facing, Form form) {}

        private final Map<String, ChairBlock> chairs = new HashMap<>();
        private FurnitureMeshes chairShapes;
        private final Map<ModelIdentifier, BedroomModel.Key> bedroom = new HashMap<>();
        private BedroomModel.Library bedroomShapes;
        private FurnitureMeshes joineryShapes;
        private final Map<ModelIdentifier, BlockState> joinery = new HashMap<>();
        private final Map<String, TableBlock> tables = new HashMap<>();
        private FurnitureMeshes tableShapes;
        private FurnitureMeshes corniceShapes;
        private FurnitureMeshes lightShapes;
        private LightFixtureModel.Library fixtures;

        private record Panel(PanellingBlock block, Direction front, PanellingBlock.Part part) {}
        private final Map<Panel, PanellingModel> panelModels = new ConcurrentHashMap<>();
        private final Map<String, PanellingBlock> panelling = new HashMap<>();
        private PanellingMeshes panelShapes;

        private record Cabinet(CabinetBlock block, Direction front, CabinetBlock.Part part) {}
        private final Map<Cabinet, CabinetModel> cabinetModels = new ConcurrentHashMap<>();
        private final Renderer renderer;
        private final DoorLeaves.Rows rows;
        private final Map<String, CabinetBlock> cabinets = new HashMap<>();
        private CabinetMeshes library;
        private final Map<String, Style> styles = new HashMap<>();
        private record Surface(BlockState state, String pattern, String trim) {}
        private final FloorInlay.Layouts floors = new FloorInlay.Layouts();
        private final Map<String, FloorInlay.Library> inlays = new ConcurrentHashMap<>();
        private final Map<ModelIdentifier, Surface> polishedStates = new HashMap<>();
        private final Map<String, PolishedModel.Library> polished = new ConcurrentHashMap<>();
        private final Map<Books, BookshelfModel.Bank> books = new ConcurrentHashMap<>();
        private final Map<Books, BookshelfModel.Bank> doorBooks = new ConcurrentHashMap<>();
        private final Map<Direction, Mesh> doorPulls = new ConcurrentHashMap<>();
        private final Map<String, Sprite[]> tiles = new ConcurrentHashMap<>();
        private final Map<Boards, BookshelfModel.Panels[]> boards = new ConcurrentHashMap<>();
        private final Map<Direction, BakedModel> pulls = new ConcurrentHashMap<>();
        private final Map<String, DoorLeaves.Casework> casework = new ConcurrentHashMap<>();
        private final Map<Style, DoorLeaves> leaves = new ConcurrentHashMap<>();
        private final Map<Case, BakedModel> cases = new ConcurrentHashMap<>();

        Models(Renderer renderer) {
            this.renderer = renderer != null ? renderer : IndigoRenderer.INSTANCE;
            rows = new DoorLeaves.Rows(this.renderer);
            Oikos.POLISHED.forEach((path, block) -> registerSurface(path, block, path.substring(0, path.indexOf('_')), null));
            Oikos.PARQUET.forEach((path, block) -> registerSurface(path, block, path.substring(0, path.lastIndexOf('_')), null));
            Oikos.INLAID.forEach((path, floor) -> registerSurface(path, floor.block(), floor.pattern(), floor.trim()));
            Oikos.JOINERY.forEach((path, block) -> {
                for (var state : block.getStateManager().getStates()) joinery.put(BlockModels.getModelId(state), state);
                joinery.put(new ModelIdentifier(Oikos.MOD_ID, path, "inventory"), block.getDefaultState());
            });
            for (var piece : Oikos.BEDROOM) {
                for (var state : ((Block) piece).getStateManager().getStates()) {
                    bedroom.put(BlockModels.getModelId(state), new BedroomModel.Key(piece, state));
                }
                bedroom.put(new ModelIdentifier(Oikos.MOD_ID, piece.path(), "inventory"), new BedroomModel.Key(piece, null));
            }
            for (var block : Oikos.TABLES) tables.put(block.path(), block);
            for (var block : Oikos.CHAIRS) {
                chairs.put(block.path(), block);
            }
            for (var block : Oikos.PANELLING) {
                panelling.put(block.wood() + "_" + block.style() + "_panelling", block);
            }
            for (var block : Oikos.CABINETS) {
                cabinets.put(block.wood() + "_" + block.style() + "_cabinet", block);
            }
            for (BookBinding binding : BookBinding.values()) {
                for (String wood : Oikos.WOODS) {
                    var style = new Style(wood, binding);
                    String shelf = binding.shelfId(wood);
                    styles.put(shelf, style);
                    styles.put(shelf + "_door", style);
                }
            }
        }

        private void registerSurface(String path, Block block, String pattern, String trim) {
            boolean flooring = path.endsWith("_block") || path.endsWith("_layer") || path.endsWith("_stairs");
            for (var state : block.getStateManager().getStates()) {
                polishedStates.put(BlockModels.getModelId(state), new Surface(state, pattern, trim));
                if (flooring) floors.register(state, pattern, trim);
            }
            if (trim != null || block instanceof ShallowStairsBlock) {
                var icon = new ModelIdentifier(Oikos.MOD_ID, path, "inventory");
                var state = block.getDefaultState();
                if (block instanceof StairsBlock) state = state.with(StairsBlock.FACING, Direction.SOUTH);
                polishedStates.put(icon, new Surface(state, pattern, trim));
            }
        }

        BakedModel wrap(BakedModel model, ModelIdentifier id, Baker baker, Function<SpriteIdentifier, Sprite> textures) {
            if (id.getPath().endsWith("_coffered_ceiling") && !id.getVariant().equals("inventory")) {
                for (var coffer : Oikos.COFFERS) if (id.getPath().equals(coffer.path())) {
                    String opposite = coffer.wood().equals("oak") ? "walnut" : "oak";
                    var main = tiles.computeIfAbsent(coffer.wood(), wood -> loadTiles(wood, textures));
                    var veneer = tiles.computeIfAbsent(opposite, wood -> loadTiles(wood, textures));
                    return new CofferModel(model, coffer, baker, renderer, main, veneer);
                }
            }
            if (id.getPath().endsWith("_cornice") && !id.getVariant().equals("inventory")) {
                for (var trim : Oikos.CORNICES) if (id.getPath().equals(trim.path())) {
                    String other = trim.wood().equals("oak") ? "walnut" : "oak";
                    return new CorniceModel(model, cornices(), trim.style(),
                            tiles.computeIfAbsent(trim.wood(), w -> loadTiles(w, textures)),
                            tiles.computeIfAbsent(other, w -> loadTiles(w, textures)));
                }
            }
            var surface = polishedStates.get(id);
            if (surface != null) {
                var surfaces = polished.computeIfAbsent(surface.pattern(), key -> new PolishedModel.Library(renderer,
                        tiles.computeIfAbsent(key, w -> loadTiles(w, textures))));
                FloorInlay border = null;
                if (surface.trim() != null) {
                    var trim = inlays.computeIfAbsent(surface.trim(), key -> new FloorInlay.Library(renderer,
                            loadTiles("inlay/" + key, textures, FloorInlay.TILES)));
                    border = new FloorInlay(floors, surface.state(), trim);
                }
                return surfaces.wrap(model, surface.state(), "inventory".equals(id.getVariant()), border);
            }
            var joineryState = joinery.get(id);
            if (joineryState != null) {
                String wood = id.getPath().startsWith("oak_") ? "oak" : "walnut";
                String other = wood.equals("oak") ? "walnut" : "oak";
                return new JoineryModel(model, joineryShapes(), joineryState, "inventory".equals(id.getVariant()),
                        tiles.computeIfAbsent(wood, w -> loadTiles(w, textures)),
                        tiles.computeIfAbsent(other, w -> loadTiles(w, textures)));
            }
            var piece = bedroom.get(id);
            if (piece != null) return bedroom(model, piece, textures);
            TableBlock table = tables.get(id.getPath());
            if (table != null) return table(model, table, id.getVariant(), textures);
            Style style = styles.get(id.getPath());
            CabinetBlock cabinet = cabinets.get(id.getPath());
            PanellingBlock panel = panelling.get(id.getPath());
            ChairBlock chair = chairs.get(id.getPath());
            boolean plate = id.getPath().endsWith("_light_switch")
                    && Oikos.SWITCHES.stream().anyMatch(block -> block.path().equals(id.getPath()));
            LightFixture light = LightFixture.fromId(id.getPath());
            if (!plate && light == null && style == null && cabinet == null && panel == null && chair == null) return model;
            String variant = id.getVariant();
            if (plate && variant.equals("inventory")) {
                return new LightFixtureModel(model, fixtures(textures), id.getPath(), Direction.NORTH, variant);
            }
            if (light != null && variant.equals("inventory")) return light(model, light, Direction.NORTH, variant, textures);
            if (chair != null && variant.equals("inventory")) {
                return chair(model, chair, Direction.NORTH, true, false, textures);
            }
            int start = variant.indexOf("facing=");
            if (start < 0) return model;
            int comma = variant.indexOf(',', start);
            Direction front = Direction.byName(variant.substring(start + 7, comma < 0 ? variant.length() : comma));
            if (front == null || front.getAxis() == Direction.Axis.Y) return model;
            if (plate) return new LightFixtureModel(model, fixtures(textures), id.getPath(), front, variant);
            if (light != null) return light(model, light, front, variant, textures);
            if (chair != null) return chair(model, chair, front, false, variant.contains("half=upper"), textures);
            if (panel != null) {
                for (var part : PanellingBlock.Part.values()) {
                    if (variant.contains("part=" + part.asString())) {
                        return panelModels.computeIfAbsent(new Panel(panel, front, part), key -> {
                            var main = tiles.computeIfAbsent(panel.wood(), w -> loadTiles(w, textures));
                            String opposite = panel.wood().equals("oak") ? "walnut" : "oak";
                            var veneer = tiles.computeIfAbsent(opposite, w -> loadTiles(w, textures));
                            return new PanellingModel(model, panels(), main, veneer, panel.style(), front, part);
                        });
                    }
                }
                return model;
            }
            if (cabinet != null) {
                for (var part : CabinetBlock.Part.values()) {
                    if (variant.contains("part=" + part.asString())) {
                        return cabinetModels.computeIfAbsent(new Cabinet(cabinet, front, part), key -> {
                            var main = tiles.computeIfAbsent(cabinet.wood(), w -> loadTiles(w, textures));
                            String opposite = cabinet.wood().equals("oak") ? "walnut" : "oak";
                            var other = tiles.computeIfAbsent(opposite, w -> loadTiles(w, textures));
                            return new CabinetModel(model, library(textures), main, other, cabinet.style(), front, part);
                        });
                    }
                }
                return model;
            }
            // A closed door and an ordinary shelf have different depths.
            // Reversed open states use the same frame as the opposite facing.
            boolean open = variant.contains(",open=true");
            Form form = open ? Form.OPEN : id.getPath().endsWith("_door") ? Form.CLOSED : Form.SHELF;
            Direction side = open && variant.contains("swing_back=true") ? front.getOpposite() : front;
            return cases.computeIfAbsent(new Case(style, side, form), key -> {
                Sprite[] grain = tiles.computeIfAbsent(style.wood, wood -> loadTiles(wood, textures));
                var frame = boards.computeIfAbsent(new Boards(style.wood, side, form),
                        k -> BookshelfModel.bakeCabinet(model, renderer, grain, open));
                if (open) {
                    DoorLeaves panels = leaves.computeIfAbsent(style, s -> bakeLeaves(s, baker, grain));
                    return new OpenDoorModel(model, frame, panels);
                }
                if (form == Form.CLOSED) {
                    var handle = doorPulls.computeIfAbsent(front, f -> {
                        var source = pull(f, baker);
                        return BookshelfModel.bakePull(BookshelfModel.mountPull(source, renderer, f), renderer);
                    });
                    return new BookshelfModel(model, front, doorBank(style.binding, front, baker), null, frame, handle);
                }
                return new BookshelfModel(model, front, bank(style.binding, front, baker),
                        bank(style.binding, front.getOpposite(), baker), frame, null);
            });
        }

        private BookshelfModel.Bank doorBank(BookBinding binding, Direction front, Baker baker) {
            return doorBooks.computeIfAbsent(new Books(binding, front),
                    key -> bank(binding, front, baker).inDoor(renderer, front));
        }

        private synchronized LightFixtureModel.Library fixtures(Function<SpriteIdentifier, Sprite> textures) {
            if (fixtures == null) {
                fixtures = new LightFixtureModel.Library(renderer, path -> sprite(textures, "block/lights/" + path));
            }
            return fixtures;
        }

        private synchronized BakedModel light(BakedModel model, LightFixture fixture, Direction front, String variant,
                                              Function<SpriteIdentifier, Sprite> textures) {
            boolean item = variant.equals("inventory"), lit = variant.contains("lit=true");
            if (fixture != LightFixture.GEORGIAN_PICTURE) {
                return new LightFixtureModel(model, fixtures(textures), fixture, front, variant);
            }
            if (lightShapes == null) {
                lightShapes = new FurnitureMeshes(renderer, "/assets/oikos/lights/meshes.bin.gz",
                        sprite(textures, "block/light/diffuser"), sprite(textures, "block/cabinet/brass"));
            }
            return new PictureLightModel(model, lightShapes, front, item,
                    lit ? sprite(textures, "block/light/diffuser_lit") : null, variant.contains("size=large"));
        }

        private static Sprite sprite(Function<SpriteIdentifier, Sprite> textures, String path) {
            return textures.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE,
                    new Identifier(Oikos.MOD_ID, path)));
        }

        private synchronized FurnitureMeshes joineryShapes() {
            if (joineryShapes == null) joineryShapes = new FurnitureMeshes(renderer,
                    "/assets/oikos/joinery/meshes.bin.gz", null);
            return joineryShapes;
        }

        private synchronized BedroomModel bedroom(BakedModel model, BedroomModel.Key key,
                                                   Function<SpriteIdentifier, Sprite> textures) {
            if (bedroomShapes == null) {
                bedroomShapes = new BedroomModel.Library(renderer, path -> sprite(textures, "block/" + path));
            }
            var main = tiles.computeIfAbsent(key.piece().wood(), wood -> loadTiles(wood, textures));
            String other = key.piece().wood().equals("oak") ? "walnut" : "oak";
            var veneer = tiles.computeIfAbsent(other, wood -> loadTiles(wood, textures));
            return new BedroomModel(model, bedroomShapes, main, veneer, key);
        }

        private synchronized TableModel table(BakedModel model, TableBlock block, String variant,
                                              Function<SpriteIdentifier, Sprite> textures) {
            if (tableShapes == null) {
                tableShapes = new FurnitureMeshes(renderer, "/assets/oikos/tables/meshes.bin.gz", null);
            }
            var timber = tiles.computeIfAbsent(block.wood(), wood -> loadTiles(wood, textures));
            String opposite = block.wood().equals("oak") ? "walnut" : "oak";
            var veneer = tiles.computeIfAbsent(opposite, wood -> loadTiles(wood, textures));
            return new TableModel(model, tableShapes, timber, veneer, block.style(),
                    variant.equals("height=low"), variant.equals("inventory"));
        }

        private synchronized ChairModel chair(BakedModel model, ChairBlock block, Direction front,
                                              boolean item, boolean upper, Function<SpriteIdentifier, Sprite> textures) {
            if (chairShapes == null) {
                var gilt = new Identifier(Oikos.MOD_ID, "block/chair/gilt");
                chairShapes = new FurnitureMeshes(renderer, "/assets/oikos/chairs/meshes.bin.gz",
                        textures.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, gilt)));
            }
            var timber = tiles.computeIfAbsent(block.wood(), wood -> loadTiles(wood, textures));
            String opposite = block.wood().equals("oak") ? "walnut" : "oak";
            var veneer = tiles.computeIfAbsent(opposite, wood -> loadTiles(wood, textures));
            return new ChairModel(model, chairShapes, timber, veneer, block.design(), front, item, upper);
        }

        private synchronized FurnitureMeshes cornices() {
            if (corniceShapes == null) {
                corniceShapes = new FurnitureMeshes(renderer, "/assets/oikos/cornices/meshes.bin.gz", null);
            }
            return corniceShapes;
        }

        private synchronized PanellingMeshes panels() {
            if (panelShapes == null) {
                panelShapes = new PanellingMeshes(renderer);
            }
            return panelShapes;
        }

        private synchronized CabinetMeshes library(Function<SpriteIdentifier, Sprite> textures) {
            if (library == null) {
                var palette = new Identifier(Oikos.MOD_ID, "block/cabinet/palette");
                var brass = new Identifier(Oikos.MOD_ID, "block/cabinet/brass");
                library = new CabinetMeshes(renderer,
                        textures.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, palette)),
                        textures.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, brass)));
            }
            return library;
        }

        private DoorLeaves bakeLeaves(Style style, Baker baker, Sprite[] grain) {
            var body = casework.computeIfAbsent(style.wood, wood -> {
                var door = new Identifier(Oikos.MOD_ID, "block/" + style.binding.shelfId(wood) + "_door");
                return DoorLeaves.Casework.bake(baker.bake(door, ModelRotation.X0_Y0),
                        renderer, grain, BookshelfModel.bakePull(pull(Direction.NORTH, baker), renderer));
            });
            return new DoorLeaves(body, doorBank(style.binding, Direction.NORTH, baker), rows);
        }

        private BakedModel pull(Direction front, Baker baker) {
            return pulls.computeIfAbsent(BookshelfModel.pullFacing(front),
                    axis -> baker.bake(PULL, rotation(axis)));
        }

        private BookshelfModel.Bank bank(BookBinding binding, Direction side, Baker baker) {
            return books.computeIfAbsent(new Books(binding, side), key -> bakeBooks(binding, side, baker, renderer));
        }
    }

    private static Identifier bookId(BookBinding binding, int layout) {
        return new Identifier(Oikos.MOD_ID, binding.modelRoot() + "books/" + layout);
    }

    private static Identifier jointId(BookBinding binding, int layout, String end) {
        String name = layout == Synapheia.LAYOUTS ? "edge" : Integer.toString(layout);
        return new Identifier(Oikos.MOD_ID, binding.modelRoot() + "join/" + name + "_" + end);
    }

    private static Sprite[] loadTiles(String wood, Function<SpriteIdentifier, Sprite> textureGetter) {
        return loadTiles(wood, textureGetter, Synapheia.TILES);
    }

    private static Sprite[] loadTiles(String wood, Function<SpriteIdentifier, Sprite> textureGetter, int count) {
        Sprite[] tiles = new Sprite[count];
        for (int i = 0; i < tiles.length; i++) {
            Identifier texture = new Identifier(Oikos.MOD_ID, "block/" + wood + "/" + i);
            tiles[i] = textureGetter.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, texture));
        }
        return tiles;
    }

    static ModelRotation rotation(Direction side) {
        return switch (side) {
            case NORTH -> ModelRotation.X0_Y0;
            case EAST -> ModelRotation.X0_Y90;
            case SOUTH -> ModelRotation.X0_Y180;
            case WEST -> ModelRotation.X0_Y270;
            default -> throw new IllegalArgumentException("Books face horizontally");
        };
    }

    private static BookshelfModel.Bank bakeBooks(BookBinding binding, Direction side, Baker baker, Renderer renderer) {
        var bank = new BookshelfModel.Books[Synapheia.LAYOUTS];
        var left = new BookshelfModel.Books[Synapheia.LAYOUTS + 1];
        var right = new BookshelfModel.Books[Synapheia.LAYOUTS + 1];
        ModelRotation rotation = rotation(side);
        for (int i = 0; i < bank.length; i++) {
            bank[i] = BookshelfModel.Books.bake(baker.bake(bookId(binding, i), rotation), renderer);
        }
        for (int i = 0; i < left.length; i++) {
            left[i] = BookshelfModel.Books.bake(baker.bake(jointId(binding, i, "left"), rotation), renderer);
            right[i] = BookshelfModel.Books.bake(baker.bake(jointId(binding, i, "right"), rotation), renderer);
        }
        return new BookshelfModel.Bank(bank, left, right);
    }
}
