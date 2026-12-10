package me.libreh.trackercompass.api;

import com.mojang.serialization.MapCodec;
import eu.pb4.predicate.api.AbstractPredicate;
import eu.pb4.predicate.api.PredicateContext;
import eu.pb4.predicate.api.PredicateRegistry;
import eu.pb4.predicate.api.PredicateResult;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public final class SelectedTargetPredicate extends AbstractPredicate {
    public static final Identifier ID = Identifier.parse("trackercompass:selected");
    public static final MapCodec<SelectedTargetPredicate> CODEC = MapCodec.unit(() -> SelectedTargetPredicate.INSTANCE);
    public static final SelectedTargetPredicate INSTANCE = new SelectedTargetPredicate();

    static final ScopedValue<TrackerTargetResolver.ResolveRequest> REQUEST = ScopedValue.newInstance();

    private SelectedTargetPredicate() {
        super(ID, CODEC);
    }

    public static void register() {
        PredicateRegistry.register(ID, CODEC);
    }

    @Override
    public PredicateResult<?> test(PredicateContext context) {
        if (!REQUEST.isBound() || !context.hasEntity()) return PredicateResult.ofBoolean(false);
        var request = REQUEST.get();
        UUID pinned = request.pinnedTargetLookup().apply(request.observer().getUUID());
        return PredicateResult.ofBoolean(context.entity().getUUID().equals(pinned));
    }
}
