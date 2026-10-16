package com.jarvis.domain.general;

import java.util.Set;

/** Entrega um General equipado só com as ferramentas dos grupos pedidos (vazio = só conversa). */
public interface FabricaDeGenerais {

    GeneralJarvis para(Set<Grupo> grupos);
}
