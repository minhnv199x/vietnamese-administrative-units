package vn.pmtn.vnadmin.normalization.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.admin.AdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

@Configuration
public class VadsNormalizationConfig {

    /** Loaded at startup so an invalid dictionary stops the application instead of failing requests. */
    @Bean
    public VadsRules vadsRules(
            @Value("${vnadmin.vads.rules-resource:classpath:" + VadsRuleLoader.DEFAULT_RULES + "}") Resource rules,
            @Value("${vnadmin.vads.abbreviations-resource:classpath:" + VadsRuleLoader.DEFAULT_ABBREVIATIONS + "}")
            Resource abbreviations) {
        return VadsRuleLoader.load(rules, abbreviations);
    }

    @Bean
    public VadsAddressNormalizer vadsAddressNormalizer(VadsRules rules, AdministrativeNameIndex index) {
        return new VadsAddressNormalizer(rules, index);
    }
}
