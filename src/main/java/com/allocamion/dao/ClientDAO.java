package com.allocamion.dao;

import java.util.List;
import com.allocamion.model.Client;

public interface ClientDAO extends GenericDAO<Client> {

    List<Client> rechercher(String motCle);

    boolean emailExiste(String email);
}