import { useState } from 'react';
import { BrowserRouter, Link, Route, Routes } from 'react-router-dom';
import { Globe, ShieldCheck } from 'lucide-react';
import { Lang } from './i18n/translations';
import { LandingPage } from './pages/LandingPage';
import { AssetCardPage } from './pages/AssetCardPage';
import { ScorecardPage } from './pages/ScorecardPage';
import { ProductionConsolePage } from './pages/ProductionConsolePage';
import { SandboxTourPage } from './pages/SandboxTourPage';

export function App() {
  const [lang, setLang] = useState<Lang>('en');

  return (
    <BrowserRouter>
      <div className="min-h-screen flex flex-col bg-slate-50">
        <header className="no-print bg-slate-900 text-white border-b border-slate-800 sticky top-0 z-40">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 h-14 flex items-center justify-between gap-4">
            <Link to="/" className="flex items-center gap-2 font-bold tracking-tight text-lg">
              <ShieldCheck className="w-5 h-5 text-amber-400" />
              <span>CivicWarranty</span>
            </Link>

            <nav className="flex items-center gap-5 text-sm font-medium text-slate-300">
              <Link to="/sandbox" className="hover:text-amber-300 transition">
                Guided Tour (/sandbox)
              </Link>
              <Link to="/scorecard" className="hover:text-white transition">
                Scorecard &amp; Open Data
              </Link>
              <Link to="/console" className="hover:text-white transition">
                Production Console
              </Link>
              <div className="flex items-center gap-1.5 bg-slate-800 px-2.5 py-1 rounded-md border border-slate-700">
                <Globe className="w-3.5 h-3.5 text-amber-400" />
                <select
                  aria-label="Language"
                  value={lang}
                  onChange={(e) => setLang(e.target.value as Lang)}
                  className="bg-transparent text-xs text-white outline-none"
                >
                  <option value="en" className="text-slate-900">English</option>
                  <option value="hi" className="text-slate-900">हिन्दी (Hindi)</option>
                  <option value="kn" className="text-slate-900">ಕನ್ನಡ (Kannada)</option>
                </select>
              </div>
            </nav>
          </div>
        </header>

        <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6">
          <Routes>
            <Route path="/" element={<LandingPage lang={lang} />} />
            <Route path="/assets/:assetCode" element={<AssetCardPage lang={lang} />} />
            <Route path="/scorecard" element={<ScorecardPage />} />
            <Route path="/console" element={<ProductionConsolePage />} />
            <Route path="/sandbox" element={<SandboxTourPage lang={lang} />} />
          </Routes>
        </main>
      </div>
    </BrowserRouter>
  );
}

export default App;
