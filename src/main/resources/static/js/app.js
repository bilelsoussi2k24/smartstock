/* SmartStock — interactions globales */
(function () {
    "use strict";

    document.addEventListener("DOMContentLoaded", function () {
        // --- menu lateral mobile
        var toggle = document.querySelector("[data-sidebar-toggle]");
        var backdrop = document.querySelector(".sidebar-backdrop");
        if (toggle) {
            toggle.addEventListener("click", function () {
                document.body.classList.toggle("sidebar-open");
            });
        }
        if (backdrop) {
            backdrop.addEventListener("click", function () {
                document.body.classList.remove("sidebar-open");
            });
        }

        // --- confirmation avant suppression
        document.querySelectorAll("form[data-confirm]").forEach(function (form) {
            form.addEventListener("submit", function (event) {
                if (!window.confirm(form.getAttribute("data-confirm"))) {
                    event.preventDefault();
                }
            });
        });

        // --- disparition des messages
        document.querySelectorAll(".alert-auto").forEach(function (alert) {
            window.setTimeout(function () {
                alert.style.transition = "opacity .35s, transform .35s";
                alert.style.opacity = "0";
                alert.style.transform = "translateY(-6px)";
                window.setTimeout(function () { alert.remove(); }, 380);
            }, 5000);
        });

        // --- compteurs animes sur les cartes KPI
        document.querySelectorAll("[data-counter]").forEach(function (el) {
            var cible = parseFloat(el.getAttribute("data-counter"));
            var decimales = parseInt(el.getAttribute("data-decimals") || "0", 10);
            var suffixe = el.getAttribute("data-suffix") || "";
            if (isNaN(cible)) { return; }
            var debut = performance.now();
            var duree = 900;
            var termine = false;
            function format(v) {
                return v.toLocaleString("fr-FR", {
                    minimumFractionDigits: decimales,
                    maximumFractionDigits: decimales
                });
            }
            function frame(maintenant) {
                var progression = Math.min(1, (maintenant - debut) / duree);
                var eased = 1 - Math.pow(1 - progression, 3);
                el.textContent = format(cible * eased) + suffixe;
                if (progression < 1) {
                    window.requestAnimationFrame(frame);
                } else {
                    termine = true;
                }
            }
            el.textContent = format(0) + suffixe;
            window.requestAnimationFrame(frame);
            // Filet de securite : dans un onglet en arriere-plan l'animation est
            // suspendue, on affiche alors directement la valeur finale.
            window.setTimeout(function () {
                if (!termine) { el.textContent = format(cible) + suffixe; }
            }, 1300);
        });

        // --- barres de progression animees
        document.querySelectorAll(".progress-xl > span, .stock-bar > span").forEach(function (bar) {
            var largeur = bar.style.width;
            bar.style.width = "0%";
            window.setTimeout(function () { bar.style.width = largeur; }, 120);
        });

        // --- recherche instantanee cote client (tableaux / listes)
        document.querySelectorAll("[data-filter-input]").forEach(function (input) {
            var cible = document.querySelector(input.getAttribute("data-filter-input"));
            if (!cible) { return; }
            input.addEventListener("input", function () {
                var q = input.value.toLowerCase().trim();
                var visibles = 0;
                cible.querySelectorAll("[data-search]").forEach(function (ligne) {
                    var match = ligne.getAttribute("data-search").toLowerCase().indexOf(q) !== -1;
                    ligne.style.display = match ? "" : "none";
                    if (match) { visibles++; }
                });
                var compteur = document.querySelector("[data-filter-count]");
                if (compteur) { compteur.textContent = visibles; }
            });
        });

        // --- accordeon des notifications du header
        var notifBtn = document.querySelector("[data-notif-toggle]");
        var notifPanel = document.querySelector("[data-notif-panel]");
        if (notifBtn && notifPanel) {
            notifBtn.addEventListener("click", function (event) {
                event.stopPropagation();
                notifPanel.classList.toggle("open");
            });
            document.addEventListener("click", function (event) {
                if (!notifPanel.contains(event.target)) { notifPanel.classList.remove("open"); }
            });
        }
    });

    /** Formatage monetaire commun (DT). */
    window.formatDT = function (valeur) {
        return new Intl.NumberFormat("fr-FR", {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        }).format(valeur) + " DT";
    };

    /** Theme commun des graphiques Chart.js. */
    window.smartChartDefaults = function () {
        if (typeof Chart === "undefined") { return; }
        Chart.defaults.font.family = '"Segoe UI", system-ui, sans-serif';
        Chart.defaults.font.size = 11.5;
        Chart.defaults.color = "#667085";
        Chart.defaults.plugins.tooltip.backgroundColor = "#101828";
        Chart.defaults.plugins.tooltip.padding = 10;
        Chart.defaults.plugins.tooltip.cornerRadius = 10;
        Chart.defaults.plugins.tooltip.titleFont = { weight: "600", size: 12 };
        Chart.defaults.plugins.tooltip.bodyFont = { size: 12 };
        Chart.defaults.plugins.legend.labels.usePointStyle = true;
        Chart.defaults.plugins.legend.labels.boxWidth = 8;
        Chart.defaults.plugins.legend.labels.boxHeight = 8;
    };
})();
