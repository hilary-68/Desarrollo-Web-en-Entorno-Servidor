package com.example.demo;


import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.HashMap;
import java.util.Map;


public class RepositorioStock {
    protected Map<String, Integer> stock;
    protected final static String RUTA_FICHERO = "stock.data";

    public RepositorioStock() {
        super();
        stock = load();
    }

    public Map<String, Integer> load() {
        try (ObjectInputStream entrada = 
        		new ObjectInputStream(new FileInputStream(RUTA_FICHERO))) {
            return (HashMap<String, Integer>) entrada.readObject();
        } catch (ClassNotFoundException | IOException e) {
            System.err.println("Problema leyendo archivo " + RUTA_FICHERO);
            return new HashMap<String, Integer>();
        }
    }

    public boolean save() {
        try (ObjectOutputStream salida = 
        		new ObjectOutputStream(new FileOutputStream(RUTA_FICHERO))) {
            salida.writeObject(stock);
        } catch (IOException e1) {
            System.err.println("ERROR GUARDANDO STOCK");
            return false;
        }
        return true;
    }

    public Map<String, Integer> getAll() {
        return stock;
    }

    public Integer getOne(String producto) {
        return stock.get(producto);
    }

    public void add(String producto, Integer cantidad) {
        stock.put(producto, cantidad);
        save();
    }

    public void del(String producto) {
        stock.remove(producto);
        save();
    }

    public void modify(String producto, Integer cantidad) {
        stock.put(producto, cantidad);
        save();
    }

    public void inicializar() {
        stock.clear();
        stock.put("Frieren: Tras finalizar el viaje Vol.1", 15);
        stock.put("Naruto Shippuden Vol.50", 8);
        stock.put("Gokurakugai Vol1", 12);
        stock.put("Demon Slayer Vol.1", 20);
        stock.put("Jujutsu Kaisen Vol.10", 10);
        stock.put("Tokio Ghoul Vol.1", 14);
        stock.put("Chainsaw Man Vol.1", 9);
        stock.put("Spy x Family Vol.1", 18);
        stock.put("Death Note Vol.1", 7);
        stock.put("Los diarios de la Boticaria Vol.1", 11);
        save();
        System.out.println("Stock inicializado correctamente");
    }
}