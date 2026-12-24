package com.oliver.oikos.client;

import com.oliver.oikos.BookBinding;
import com.oliver.oikos.Oikos;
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
    }

    private static void registerModels(ModelLoadingPlugin.Context context) {
        var models = new Models(RendererAccess.INSTANCE.getRenderer());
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
                    || !Oikos.MOD_ID.equals(id.getNamespace()) || !id.getVariant().startsWith("facing=")) {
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
        private record Boards(String wood, Direction facing, boolean open) {}
        private record Case(Style style, Direction facing, boolean open) {}

        private final Renderer renderer;
        private final Map<String, Style> styles = new HashMap<>();
        private final Map<Books, BookshelfModel.Bank> books = new ConcurrentHashMap<>();
        private final Map<String, Sprite[]> tiles = new ConcurrentHashMap<>();
        private final Map<Boards, BookshelfModel.Panels[]> boards = new ConcurrentHashMap<>();
        private final Map<Direction, Mesh> pulls = new ConcurrentHashMap<>();
        private final Map<String, DoorLeaves.Casework> casework = new ConcurrentHashMap<>();
        private final Map<Style, DoorLeaves> leaves = new ConcurrentHashMap<>();
        private final Map<Case, BakedModel> cases = new ConcurrentHashMap<>();

        Models(Renderer renderer) {
            this.renderer = renderer;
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
            Style style = styles.get(id.getPath());
            if (style == null) return model;
            String variant = id.getVariant();
            int comma = variant.indexOf(',');
            Direction front = Direction.byName(variant.substring("facing=".length(), comma < 0 ? variant.length() : comma));
            if (front == null || front.getAxis() == Direction.Axis.Y) return model;
            // The door pose comes from block state at draw time. A closed door
            // shares the complete model of the corresponding regular shelf.
            boolean open = variant.contains(",open=true");
            return cases.computeIfAbsent(new Case(style, front, open), key -> {
                Sprite[] grain = renderer == null ? null :
                        tiles.computeIfAbsent(style.wood, wood -> loadTiles(wood, textures));
                var frame = renderer == null ? null :
                        boards.computeIfAbsent(new Boards(style.wood, front, open),
                                k -> BookshelfModel.bakeCabinet(model, renderer, grain, open));
                if (open) {
                    DoorLeaves panels = renderer == null ? null :
                            leaves.computeIfAbsent(style, s -> bakeLeaves(s, baker, grain));
                    return new OpenDoorModel(model, frame, panels);
                }
                return new BookshelfModel(model, front, bank(style.binding, front, baker),
                        bank(style.binding, front.getOpposite(), baker), frame, pull(front, baker));
            });
        }

        private DoorLeaves bakeLeaves(Style style, Baker baker, Sprite[] grain) {
            var body = casework.computeIfAbsent(style.wood, wood -> {
                var shelf = new Identifier(Oikos.MOD_ID, "block/" + style.binding.shelfId(wood));
                return DoorLeaves.Casework.bake(baker.bake(shelf, ModelRotation.X0_Y0),
                        renderer, grain, pull(Direction.NORTH, baker));
            });
            return new DoorLeaves(body, bank(style.binding, Direction.NORTH, baker),
                    bank(style.binding, Direction.SOUTH, baker));
        }

        private Mesh pull(Direction front, Baker baker) {
            if (renderer == null) return null;
            return pulls.computeIfAbsent(BookshelfModel.pullFacing(front),
                    axis -> BookshelfModel.bakePull(baker.bake(PULL, rotation(axis)), renderer));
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
        if (renderer != null) {
            for (int i = 0; i < left.length; i++) {
                left[i] = BookshelfModel.Books.bake(baker.bake(jointId(binding, i, "left"), rotation), renderer);
                right[i] = BookshelfModel.Books.bake(baker.bake(jointId(binding, i, "right"), rotation), renderer);
            }
        }
        return new BookshelfModel.Bank(bank, left, right);
    }
}
