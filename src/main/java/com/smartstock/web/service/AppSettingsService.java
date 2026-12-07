package com.smartstock.web.service;

import com.smartstock.entity.AppSettings;
import com.smartstock.repository.AppSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lecture / ecriture des parametres globaux du moteur de reapprovisionnement.
 * Une seule ligne en base (id = 1) : si elle manque, des valeurs par defaut
 * sont creees puis enregistrees.
 */
@Service
@Transactional(readOnly = true)
public class AppSettingsService {

    private final AppSettingsRepository repository;

    public AppSettingsService(AppSettingsRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public AppSettings parametres() {
        return repository.findById(1L).orElseGet(() -> {
            AppSettings defauts = new AppSettings();
            defauts.setId(1L);
            return repository.save(defauts);
        });
    }

    @Transactional
    public AppSettings enregistrer(int analysisDays, BigDecimal serviceLevelZ,
                                   int defaultLeadTimeDays, int defaultCoverageDays) {
        if (analysisDays < 1 || analysisDays > 365) {
            throw new IllegalArgumentException("La periode d'analyse doit etre comprise entre 1 et 365 jours.");
        }
        double z = serviceLevelZ == null ? 0 : serviceLevelZ.doubleValue();
        if (z < 0.5 || z > 3.5) {
            throw new IllegalArgumentException("Le coefficient z doit etre compris entre 0,5 et 3,5.");
        }
        if (defaultLeadTimeDays < 1 || defaultCoverageDays < 1) {
            throw new IllegalArgumentException("Le delai et la couverture doivent etre au moins de 1 jour.");
        }
        AppSettings p = parametres();
        p.setAnalysisDays(analysisDays);
        p.setServiceLevelZ(serviceLevelZ);
        p.setDefaultLeadTimeDays(defaultLeadTimeDays);
        p.setDefaultCoverageDays(defaultCoverageDays);
        p.setUpdatedAt(LocalDateTime.now());
        return repository.save(p);
    }
}
