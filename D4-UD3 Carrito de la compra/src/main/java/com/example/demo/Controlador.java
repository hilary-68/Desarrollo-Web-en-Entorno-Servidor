package com.example.demo;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Controller
public class Controlador {

    private final RepositorioStock repositorio = new RepositorioStock();

    @GetMapping("/")
    public String inicio(HttpSession session) {
        if (session.getAttribute("nombre") != null) {
            return "redirect:/tienda";
        }
        return "inicio";
    }

    @PostMapping("/iniciar")
    public String iniciar(@RequestParam("nombre") String nombre, HttpSession session) {
        if (nombre == null || nombre.trim().isEmpty()) {
            nombre = "Invitado";
        }
        session.setAttribute("nombre", nombre.trim());
        session.setAttribute("carrito", new HashMap<String, Integer>());
        return "redirect:/tienda";
    }

    @GetMapping("/tienda")
    public String tienda(HttpSession session, Model model,
                         @RequestParam(value = "mensaje", required = false) String mensaje,
                         @RequestParam(value = "error", required = false) String error) {

        String nombre = (String) session.getAttribute("nombre");
        if (nombre == null) {
            return "redirect:/";
        }

        
        Map<String, Integer> carrito = (Map<String, Integer>) session.getAttribute("carrito");
        if (carrito == null) {
            carrito = new HashMap<>();
            session.setAttribute("carrito", carrito);
        }

        Map<String, Integer> stock = repositorio.getAll();
        for (String prod : stock.keySet()) {
            carrito.putIfAbsent(prod, 0);
        }

        model.addAttribute("nombre", nombre);
        model.addAttribute("stock", stock);
        model.addAttribute("carrito", carrito);
        model.addAttribute("total", calcularTotal(carrito));
        if (mensaje != null) model.addAttribute("mensaje", mensaje);
        if (error != null) model.addAttribute("error", error);

        return "tienda";
    }

    @PostMapping("/actualizar")
    public String actualizar(@RequestParam Map<String, String> params,
                             HttpSession session,
                             RedirectAttributes ra) {

        String nombre = (String) session.getAttribute("nombre");
        if (nombre == null) return "redirect:/";

        @SuppressWarnings("unchecked")
        Map<String, Integer> carrito = (Map<String, Integer>) session.getAttribute("carrito");
        if (carrito == null) {
            carrito = new HashMap<>();
        }

        Map<String, Integer> stock = repositorio.getAll();
        StringBuilder avisos = new StringBuilder();

        for (String producto : stock.keySet()) {
            String clave = "cantidad_" + producto.replace(" ", "_").replace(".", "");
            String valor = params.get(clave);

            int pedida = 0;
            if (valor != null && !valor.isBlank()) {
                try {
                    pedida = Integer.parseInt(valor.trim());
                    if (pedida < 0) pedida = 0;
                } catch (NumberFormatException e) {
                    pedida = 0;
                }
            }

            Integer disponible = stock.get(producto);
            if (disponible == null) disponible = 0;

            if (pedida > disponible) {
                avisos.append("\"").append(producto).append("\" solo tiene ")
                      .append(disponible).append(" unidades. ");
                pedida = disponible;
            }
            carrito.put(producto, pedida);
        }

        session.setAttribute("carrito", carrito);

        if (avisos.length() > 0) {
            ra.addAttribute("error", "Se ha ajustado el carrito: " + avisos.toString());
        } else {
            ra.addAttribute("mensaje", "Carrito actualizado");
        }
        return "redirect:/tienda";
    }

    @PostMapping("/finalizar")
    public String finalizar(HttpSession session, RedirectAttributes ra) {

        String nombre = (String) session.getAttribute("nombre");
        if (nombre == null) return "redirect:/";


        Map<String, Integer> carrito = (Map<String, Integer>) session.getAttribute("carrito");

        if (carrito == null || carrito.isEmpty()) {
            ra.addAttribute("error", "El carrito está vacío");
            return "redirect:/tienda";
        }

        boolean hayStock = true;
        Map<String, Integer> stock = repositorio.getAll();

        for (Map.Entry<String, Integer> entry : carrito.entrySet()) {
            if (entry.getValue() > 0) {
                Integer disponible = stock.get(entry.getKey());
                if (disponible == null || disponible < entry.getValue()) {
                    hayStock = false;
                    break;
                }
            }
        }

        if (!hayStock) {
            for (Map.Entry<String, Integer> entry : carrito.entrySet()) {
                Integer disponible = stock.getOrDefault(entry.getKey(), 0);
                if (entry.getValue() > disponible) {
                    entry.setValue(disponible);
                }
            }
            session.setAttribute("carrito", carrito);
            ra.addAttribute("error", "No hay stock suficiente. Se ha ajustado el carrito.");
            return "redirect:/tienda";
        }


        for (Map.Entry<String, Integer> entry : carrito.entrySet()) {
            if (entry.getValue() > 0) {
                int actual = stock.get(entry.getKey());
                repositorio.modify(entry.getKey(), actual - entry.getValue());
            }
        }


        guardarLog(nombre, carrito);


        for (String key : carrito.keySet()) {
            carrito.put(key, 0);
        }
        session.setAttribute("carrito", carrito);

        ra.addAttribute("mensaje", "¡Compra realizada correctamente! Gracias " + nombre);
        return "redirect:/tienda";
    }


    @GetMapping("/reponedor")
    public String reponedor(Model model, @RequestParam(value = "mensaje", required = false) String mensaje) {
        model.addAttribute("stock", repositorio.getAll());
        if (mensaje != null) model.addAttribute("mensaje", mensaje);
        return "reponedor";
    }

    @PostMapping("/reponer")
    public String reponer(@RequestParam Map<String, String> params, RedirectAttributes ra) {

        Map<String, Integer> stock = repositorio.getAll();

        for (String producto : stock.keySet()) {
            String clave = "nuevo_" + producto.replace(" ", "_").replace(".", "");
            String valor = params.get(clave);

            if (valor != null && !valor.isBlank()) {
                try {
                    int nuevo = Integer.parseInt(valor.trim());
                    if (nuevo >= 0) {
                        repositorio.modify(producto, nuevo);
                    }
                } catch (NumberFormatException e) {}
            }
        }

        ra.addAttribute("mensaje", "Stock actualizado");
        return "redirect:/reponedor";
    }

    @GetMapping("/inicializa")
    @ResponseBody
    public String inicializa() {
        repositorio.inicializar();
        return "Stock inicializado. Productos: " + repositorio.getAll().keySet();
    }

   
    private double calcularTotal(Map<String, Integer> carrito) {
        Map<String, Double> precios = Map.of(
                "Frieren: Tras finalizar el viaje Vol.1", 8.95,
                "Naruto Shippuden Vol.50", 9.50,
                "Gokurakugai Vol.1", 9.95,
                "Demon Slayer Vol.1", 8.50,
                "Jujutsu Kaisen Vol.10", 9.20,
                "Tokio Ghoul Vol.1", 8.80,
                "Chainsaw Man Vol.1", 9.10,
                "Spy x Family Vol.1", 8.70,
                "Death Note Vol.1", 10.50,
                "Los diarios de la Boticaria Vol.1", 9.00
        );

        double total = 0;
        for (Map.Entry<String, Integer> e : carrito.entrySet()) {
            Double precio = precios.get(e.getKey());
            if (precio != null) {
                total += e.getValue() * precio;
            }
        }
        return total;
    }

    private void guardarLog(String usuario, Map<String, Integer> carrito) {
        try (PrintWriter pw = new PrintWriter(new FileWriter("compras.log", true))) {
            String fecha = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            pw.print(fecha + " | " + usuario + " | ");
            for (Map.Entry<String, Integer> e : carrito.entrySet()) {
                if (e.getValue() > 0) {
                    pw.print(e.getKey() + "=" + e.getValue() + " ");
                }
            }
            pw.println();
        } catch (IOException e) {
            System.err.println("Error escribiendo el log");
        }
    }
}