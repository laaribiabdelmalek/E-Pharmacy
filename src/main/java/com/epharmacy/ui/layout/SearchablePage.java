package com.epharmacy.ui.layout;

/**
 * Interface implémentée par les panneaux capables de filtrer leurs données
 * depuis la barre de recherche globale {@code AppSearchBar}.
 *
 * @author E-PHARMACIE
 */
public interface SearchablePage {

    /**
     * Applique un filtre de recherche global sur les données affichées.
     *
     * @param query texte saisi dans la barre de recherche globale
     */
    void onGlobalSearch(String query);

    /**
     * Réinitialise le filtre de recherche interne sans déclencher de rechargement.
     */
    default void clearSearchFilter() {
    }
}
