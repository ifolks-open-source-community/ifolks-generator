import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface SupportedLocale {
  code: string;
  label: string;
}

export interface I18nConfig {
  supportedLocales?: (string | SupportedLocale)[];
  defaultLocale?: string;
}

@Injectable({
  providedIn: 'root',
})
export class I18nService {
  private translations: Record<string, string> = {};
  private defaultLocale: string = 'en_US';
  private supportedLocales: SupportedLocale[] = [{ code: 'en_US', label: 'English (US)' }];
  private currentLocale: string = 'en_US';

  constructor(private http: HttpClient) {}

  public setSupportedLocales(locales: (string | SupportedLocale)[]): void {
    this.supportedLocales = locales.map((loc) => (typeof loc === 'string' ? { code: loc, label: loc } : loc));
  }

  public getSupportedLocales(): SupportedLocale[] {
    return this.supportedLocales;
  }

  public getSupportedLocaleCodes(): string[] {
    return this.supportedLocales.map((l) => l.code);
  }

  public getDefaultLocale(): string {
    return this.defaultLocale;
  }

  public getCurrentLocaleLabel(): string {
    const loc = this.supportedLocales.find((l) => l.code === this.currentLocale);
    return loc ? loc.label : this.currentLocale;
  }

  public async init(config?: I18nConfig): Promise<void> {
    if (config) {
      if (config.supportedLocales && config.supportedLocales.length > 0) {
        this.supportedLocales = config.supportedLocales.map((loc) =>
          typeof loc === 'string' ? { code: loc, label: loc } : loc,
        );
      }
      if (config.defaultLocale) {
        this.defaultLocale = config.defaultLocale;
      } else if (
        this.supportedLocales.length > 0 &&
        !this.supportedLocales.some((l) => l.code === this.defaultLocale)
      ) {
        this.defaultLocale = this.supportedLocales[0].code;
      }
    }

    // Migration of legacy 'lang' key if present in localStorage
    const legacyLang = localStorage.getItem('lang');
    if (legacyLang) {
      if (!localStorage.getItem('locale')) {
        localStorage.setItem('locale', legacyLang);
      }
      localStorage.removeItem('lang');
    }

    // Determine candidate locale from storage or browser navigator
    const savedLocale = localStorage.getItem('locale');
    let candidate = this.defaultLocale;

    if (savedLocale && savedLocale.trim().length > 0) {
      candidate = savedLocale.trim();
    } else if (typeof navigator !== 'undefined' && navigator.language) {
      candidate = navigator.language.trim();
    }

    // Normalize candidate (e.g. 'fr-CA' -> lang='fr', locale='fr_CA'; 'fr' -> lang='fr', locale=null)
    const normalizedCandidate = candidate.replace(/-/g, '_');
    const parts = normalizedCandidate.split('_').filter((p) => p.length > 0);
    const candidateLang = parts.length > 0 ? parts[0].toLowerCase() : '';
    const regionPart = parts.slice(1).find((p) => p.length === 2);
    const candidateLocale = candidateLang && regionPart ? `${candidateLang}_${regionPart.toUpperCase()}` : null;

    // RFC 4647 Lookup Fallback Resolution:
    // Tier 1: Exact regional locale match (ll_CC) in supportedLocales
    const exactMatch = candidateLocale
      ? this.supportedLocales.find((l) => l.code.toLowerCase() === candidateLocale.toLowerCase())
      : undefined;

    if (exactMatch) {
      this.currentLocale = exactMatch.code;
    } else {
      // Tier 2: Base language prefix match (ll_*) in supportedLocales (e.g. fr-CA or fr -> fr_FR)
      const languageMatch = candidateLang
        ? this.supportedLocales.find((l) => l.code.toLowerCase().startsWith(`${candidateLang}_`))
        : undefined;

      if (languageMatch) {
        this.currentLocale = languageMatch.code;
      } else {
        // Tier 3: Default locale fallback
        this.currentLocale = this.defaultLocale;
      }
    }

    try {
      const loadJson = (filename: string): Promise<Record<string, string>> =>
        firstValueFrom(this.http.get<Record<string, string>>(`assets/i18n/${filename}`)).catch(() => ({}));

      // Base translation dictionaries (default locale)
      const promises: Promise<Record<string, string>>[] = [loadJson('model.json'), loadJson('main.json')];

      // Regional overlay dictionaries (loaded only for supported non-default locales)
      const supportedCodes = this.supportedLocales.map((l) => l.code);
      if (this.currentLocale !== this.defaultLocale && supportedCodes.includes(this.currentLocale)) {
        promises.push(loadJson(`model_${this.currentLocale}.json`));
        promises.push(loadJson(`main_${this.currentLocale}.json`));
      }

      const results = await Promise.all(promises);
      this.translations = Object.assign({}, ...results);
    } catch (error) {
      console.error('Failed to load translations', error);
    }
  }

  public translate(key: string, params?: Record<string, any>): string {
    let value = this.translations[key] !== undefined ? this.translations[key] : key;
    if (params && typeof params === 'object') {
      Object.keys(params).forEach((paramKey) => {
        const paramVal = params[paramKey] !== null && params[paramKey] !== undefined ? String(params[paramKey]) : '';
        value = value.replace(new RegExp(`\\{\\{\\s*${paramKey}\\s*\\}\\}|\\{${paramKey}\\}`, 'g'), paramVal);
      });
    }
    return value;
  }

  public getLocale(): string {
    return this.currentLocale;
  }

  public setLocale(locale: string): void {
    localStorage.setItem('locale', locale);
    window.location.reload();
  }

  public getLang(): string {
    return this.currentLocale.split('_')[0].toLowerCase();
  }
}
