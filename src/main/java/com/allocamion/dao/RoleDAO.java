package com.allocamion.dao;

import java.util.Optional;
import com.allocamion.model.Role;

public interface RoleDAO extends GenericDAO<Role> {

    Optional<Role> trouverParNom(String nom);
}
