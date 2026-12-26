package com.oliver.oikos.client;

import com.oliver.oikos.BookBinding;
import com.oliver.oikos.CabinetBlock;
import com.oliver.oikos.ChairBlock;
import com.oliver.oikos.TableBlock;
import com.oliver.oikos.HingeMotion;
import com.oliver.oikos.Oikos;
import com.oliver.oikos.PanellingBlock;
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
        ModelLoadingPlugin.register(OikosClient::registerModels);
        ClientTickEvents.START_WORLD_TICK.register(world -> HingeMotion.advance());
        DoorAnimations.register();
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
        private record DoorBooks(BookBinding binding, Direction side, Direction front) {}

        private final Map<String, ChairBlock> chairs = new HashMap<>();
        private FurnitureMeshes chairShapes;
        private final Map<String, TableBlock> tables = new HashMap<>();
        private FurnitureMeshes tableShapes;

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
        private final Map<Books, BookshelfModel.Bank> books = new ConcurrentHashMap<>();
        private final Map<DoorBooks, BookshelfModel.Bank> doorBooks = new ConcurrentHashMap<>();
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

        BakedModel wrap(BakedModel model, ModelIdentifier id, Baker baker, Function<SpriteIdentifier, Sprite> textures) {
            TableBlock table = tables.get(id.getPath());
            if (table != null) return table(model, table, id.getVariant().equals("inventory"), textures);
            Style style = styles.get(id.getPath());
            CabinetBlock cabinet = cabinets.get(id.getPath());
            PanellingBlock panel = panelling.get(id.getPath());
            ChairBlock chair = chairs.get(id.getPath());
            if (style == null && cabinet == null && panel == null && chair == null) return model;
            String variant = id.getVariant();
            if (chair != null && variant.equals("inventory")) {
                return chair(model, chair, Direction.NORTH, true, false, textures);
            }
            int start = variant.indexOf("facing=");
            if (start < 0) return model;
            int comma = variant.indexOf(',', start);
            Direction front = Direction.byName(variant.substring(start + 7, comma < 0 ? variant.length() : comma));
            if (front == null || front.getAxis() == Direction.Axis.Y) return model;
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
                        return BookshelfModel.bakePull(BookshelfModel.inDoor(source, renderer, f), renderer);
                    });
                    return new BookshelfModel(model, front, doorBank(style.binding, front, front, baker),
                            doorBank(style.binding, front.getOpposite(), front, baker), frame, handle);
                }
                return new BookshelfModel(model, front, bank(style.binding, front, baker),
                        bank(style.binding, front.getOpposite(), baker), frame, null);
            });
        }

        private BookshelfModel.Bank doorBank(BookBinding binding, Direction side, Direction front, Baker baker) {
            return doorBooks.computeIfAbsent(new DoorBooks(binding, side, front),
                    key -> bank(binding, side, baker).inDoor(renderer, front));
        }

        private synchronized TableModel table(BakedModel model, TableBlock block, boolean item,
                                              Function<SpriteIdentifier, Sprite> textures) {
            if (tableShapes == null) {
                tableShapes = new FurnitureMeshes(renderer, "/assets/oikos/tables/meshes.bin.gz", null);
            }
            var timber = tiles.computeIfAbsent(block.wood(), wood -> loadTiles(wood, textures));
            String opposite = block.wood().equals("oak") ? "walnut" : "oak";
            var veneer = tiles.computeIfAbsent(opposite, wood -> loadTiles(wood, textures));
            return new TableModel(model, tableShapes, timber, veneer, block.style(), item);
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
                var shelf = new Identifier(Oikos.MOD_ID, "block/" + style.binding.shelfId(wood));
                return DoorLeaves.Casework.bake(baker.bake(shelf, ModelRotation.X0_Y0),
                        renderer, grain, BookshelfModel.bakePull(pull(Direction.NORTH, baker), renderer));
            });
            return new DoorLeaves(body, bank(style.binding, Direction.NORTH, baker),
                    bank(style.binding, Direction.SOUTH, baker), rows);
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
        Sprite[] tiles = new Sprite[Synapheia.TILES];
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
