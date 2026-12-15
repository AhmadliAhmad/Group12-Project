import React from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import 'bootstrap/dist/css/bootstrap.min.css';

// Components
import MyNavbar from './components/MyNavbar';

// Pages
import LoginPage from './pages/LoginPage';
import ProductList from './pages/ProductList';
import POSPage from './pages/POSPage';
import SaleHistory from './pages/SaleHistory';
import PurchaseHistoryPage from './pages/PurchaseHistoryPage'; // Import edin

// Müştərilər
import CustomerList from './pages/CustomerList';
import CustomerDetailPage from './pages/CustomerDetailPage'; // YENİ: Profil səhifəsi

// Satınalma və Transfer
import CompanyList from './pages/CompanyList';
import PurchasePage from './pages/PurchasePage';
import TransferPage from './pages/TransferPage'; // YENİ: Transfer səhifəsi

// Maliyyə və Qaytarma
import FinancePage from './pages/FinancePage';
import ReturnPage from './pages/ReturnPage';

// Admin Səhifələri
import UsersPage from './pages/UsersPage';
import StorePage from './pages/StorePage';
import ReportsPage from './pages/ReportsPage'; // YENİ: Hesabatlar səhifəsi
import AdminSafePage from './pages/AdminSafePage'; // YENİ: Admin Kassası
import AiReorderPage from './pages/AiReorderPage'; // AI sifariş tövsiyəsi

import { Container } from 'react-bootstrap';

function App() {
    // Token varmı? (Sadə yoxlama)
    const isAuthenticated = !!sessionStorage.getItem("token");

    return (
        <Router>
            {/* Navbar yalnız giriş edilibsə görünsün */}
            {isAuthenticated && <MyNavbar />}

            <Container fluid={false} className={isAuthenticated ? "py-3" : "p-0"}>
                <Routes>
                    {/* --- LOGIN --- */}
                    <Route path="/login" element={!isAuthenticated ? <LoginPage /> : <Navigate to="/" />} />

                    {/* --- MAIN PAGES --- */}
                    <Route path="/" element={isAuthenticated ? <ProductList /> : <Navigate to="/login" />} />
                    <Route path="/products" element={isAuthenticated ? <ProductList /> : <Navigate to="/login" />} />
                    
                    {/* --- POS (SATIŞ) --- */}
                    <Route path="/pos" element={isAuthenticated ? <POSPage /> : <Navigate to="/login" />} />
                    <Route path="/sales-history" element={isAuthenticated ? <SaleHistory /> : <Navigate to="/login" />} />
                    <Route path="/return" element={isAuthenticated ? <ReturnPage /> : <Navigate to="/login" />} />
                    <Route path="/purchase-history" element={isAuthenticated ? <PurchaseHistoryPage /> : <Navigate to="/login" />} />

                    {/* --- MÜŞTƏRİLƏR --- */}
                    <Route path="/customers" element={isAuthenticated ? <CustomerList /> : <Navigate to="/login" />} />
                    {/* Dinamik ID ilə müştəri profili */}
                    <Route path="/customers/:id" element={isAuthenticated ? <CustomerDetailPage /> : <Navigate to="/login" />} />

                    {/* --- ANBAR VƏ TƏCHİZAT --- */}
                    <Route path="/companies" element={isAuthenticated ? <CompanyList /> : <Navigate to="/login" />} />
                    <Route path="/purchase" element={isAuthenticated ? <PurchasePage /> : <Navigate to="/login" />} />
                    <Route path="/transfers" element={isAuthenticated ? <TransferPage /> : <Navigate to="/login" />} />

                    {/* --- MALİYYƏ --- */}
                    <Route path="/finance" element={isAuthenticated ? <FinancePage /> : <Navigate to="/login" />} />

                    {/* --- ADMIN PAGES --- */}
                    <Route path="/users" element={isAuthenticated ? <UsersPage /> : <Navigate to="/login" />} />
                    <Route path="/stores" element={isAuthenticated ? <StorePage /> : <Navigate to="/login" />} />
                    <Route path="/reports" element={isAuthenticated ? <ReportsPage /> : <Navigate to="/login" />} />
                    <Route path="/admin-safe" element={isAuthenticated ? <AdminSafePage /> : <Navigate to="/login" />} />
                    <Route path="/ai-reorder" element={isAuthenticated ? <AiReorderPage /> : <Navigate to="/login" />} />

                    {/* --- 404 (Tapılmadı) --- */}
                    <Route path="*" element={<Navigate to={isAuthenticated ? "/" : "/login"} />} />
                </Routes>
            </Container>
        </Router>
    );
}



export default App;