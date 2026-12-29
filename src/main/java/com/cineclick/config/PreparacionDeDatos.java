package com.cineclick.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Migra y siembra los datos antes de que el servidor abra el puerto, asi nadie ve la cartelera vacia. Ademas,
 * algunos hostings solo dan CPU sin pausas hasta que se abre el puerto.
 */
@Component
@RequiredArgsConstructor
public class PreparacionDeDatos implements SmartLifecycle {

    private final MigracionDatos migracion;
    private final ObjectProvider<DataSeeder> seeder;

    private volatile boolean lista;

    @Override
    public void start() {
        migracion.run();
        seeder.ifAvailable(DataSeeder::run);
        lista = true;
    }

    @Override
    public void stop() {
        lista = false;
    }

    @Override
    public boolean isRunning() {
        return lista;
    }

    // Se arranca de menor a mayor, y el servidor web esta entre los ultimos
    @Override
    public int getPhase() {
        return 0;
    }
}
