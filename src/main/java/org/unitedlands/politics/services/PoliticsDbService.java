package org.unitedlands.politics.services;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.unitedlands.classes.database.BaseDbService;
import org.unitedlands.classes.database.Identifiable;
import org.unitedlands.libs.ormlite.dao.Dao;

public abstract class PoliticsDbService<T extends Identifiable> extends BaseDbService<T> {

    protected PoliticsDbService(Dao<T, UUID> dao) {
        super(dao);
    }

    public CompletableFuture<List<T>> loadAllAsync() {
        return readAsync("Load of all " + dao.getDataClass().getSimpleName() + " entities",
                () -> dao.queryForAll(), null);
    }

}
