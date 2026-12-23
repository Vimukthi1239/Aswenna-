import React, { createContext, useContext, useEffect, useState } from 'react';
import {
  BUSINESS_TYPES,
  CATEGORIES,
  DISTRICTS,
  ERROR_MESSAGES,
  GRADES,
  STATUS_LABELS,
  UI,
} from './translations';

const I18nContext = createContext(null);

export function I18nProvider({ children }) {
  const [lang, setLangState] = useState(() => {
    const saved = localStorage.getItem('aswenna_lang');
    return saved === 'si' || saved === 'ta' || saved === 'en' ? saved : 'si';
  });

  const setLang = (next) => {
    if (next === 'si' || next === 'ta' || next === 'en') {
      setLangState(next);
      localStorage.setItem('aswenna_lang', next);
      document.documentElement.lang = next;
    }
  };

  useEffect(() => {
    document.documentElement.lang = lang;
  }, [lang]);

  const t = (key) => UI[lang]?.[key] ?? UI.en[key] ?? key;
  const tDistrict = (code) => DISTRICTS[code]?.[lang] ?? DISTRICTS[code]?.en ?? code ?? '';
  const tCategory = (code) => CATEGORIES[code]?.[lang] ?? CATEGORIES[code]?.en ?? code ?? '';
  const categoryEmoji = (code) => CATEGORIES[code]?.emoji ?? '🌱';
  const tGrade = (code) => (code ? GRADES[code]?.[lang] ?? GRADES[code]?.en ?? code : '—');
  const tBusiness = (code) => (code ? BUSINESS_TYPES[code]?.[lang] ?? BUSINESS_TYPES[code]?.en ?? code : '');
  const tStatus = (code) => STATUS_LABELS[code]?.[lang] ?? STATUS_LABELS[code]?.en ?? code ?? '';
  const tError = (err) => {
    if (!err) return '';
    if (err.code && ERROR_MESSAGES[err.code]) {
      return ERROR_MESSAGES[err.code][lang] ?? ERROR_MESSAGES[err.code].en;
    }
    return err.message || 'Something went wrong';
  };

  return (
    <I18nContext.Provider
      value={{ lang, setLang, t, tDistrict, tCategory, categoryEmoji, tGrade, tBusiness, tStatus, tError }}
    >
      {children}
    </I18nContext.Provider>
  );
}

export function useI18n() {
  return useContext(I18nContext);
}
