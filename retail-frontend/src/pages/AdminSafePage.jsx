import React, { useEffect, useState } from 'react';
import { Container, Card, Table, Button, Modal, Form, Row, Col, Spinner } from 'react-bootstrap';
import { FaBuilding, FaWallet, FaMoneyBillWave } from 'react-icons/fa';
import { getAllStores } from '../api/storeService';
import { getManagerBalance, getManagerSafeHistory } from '../api/financeService';
import { getAllCompanies, payFromManagerSafe } from '../api/companyService';
import { formatCurrency } from '../utils/currency';
import { getCurrentUser } from '../api/authService';

const AdminSafePage = () => {
    const user = getCurrentUser();
    const isSuperAdmin = user?.role === 'ADMIN' || user?.role === 'ROLE_ADMIN';
    const canManage = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || user.role === 'MANAGER' || user.role === 'ROLE_MANAGER');

    const [stores, setStores] = useState([]);
    const [storeBalances, setStoreBalances] = useState({});
    const [loading, setLoading] = useState(true);

    const [companies, setCompanies] = useState([]);
    const [history, setHistory] = useState([]);
    
    // Payment Modal State
    const [showPaymentModal, setShowPaymentModal] = useState(false);
    const [selectedStoreId, setSelectedStoreId] = useState(null);
    const [selectedCompanyId, setSelectedCompanyId] = useState("");
    const [paymentAmount, setPaymentAmount] = useState("");

    useEffect(() => {
        if (canManage) {
            loadData();
        }
    }, [canManage]);

    const loadData = async () => {
        setLoading(true);
        try {
            const storesData = await getAllStores();
            const storesList = Array.isArray(storesData) ? storesData : (storesData.data || []);
            // Müdür yalnız öz filialını görür (managedStoreIds yoxdursa öz storeId-si)
            const myStoreIds = (user.managedStoreIds && user.managedStoreIds.length > 0)
                ? user.managedStoreIds
                : [user.storeId];
            const allowedStores = isSuperAdmin
                ? storesList
                : storesList.filter(st => myStoreIds.map(String).includes(String(st.id)));
            setStores(allowedStores);

            const compsData = await getAllCompanies();
            const compsList = Array.isArray(compsData) ? compsData : (compsData.data || []);
            setCompanies(compsList);

            // Fetch balances for each store
            const balances = {};
            await Promise.all(allowedStores.map(async (st) => {
                const bal = await getManagerBalance(st.id);
                balances[st.id] = bal;
            }));
            
            // Also fetch head office (global) admin balance if storeId=null
            // Or maybe just let them see per store. For now, we will show per store.
            
            setStoreBalances(balances);

            const historyData = await getManagerSafeHistory(isSuperAdmin ? null : user.storeId);
            setHistory(Array.isArray(historyData) ? historyData : []);
        } catch (error) {
            console.error("Məlumatlar yüklənərkən xəta:", error);
        } finally {
            setLoading(false);
        }
    };

    const handleOpenPayment = (storeId) => {
        setSelectedStoreId(storeId);
        setPaymentAmount("");
        setSelectedCompanyId("");
        setShowPaymentModal(true);
    };

    const handlePaymentSubmit = async () => {
        if (!selectedCompanyId) return alert("Zəhmət olmasa şirkət seçin!");
        if (!paymentAmount || parseFloat(paymentAmount) <= 0) return alert("Məbləğ düzgün deyil!");

        // Check if balance is sufficient
        const currentBalance = storeBalances[selectedStoreId] || 0;
        if (parseFloat(paymentAmount) > currentBalance) {
            if (!window.confirm("Kassada yetərli məbləğ yoxdur. Yenə də davam etmək istəyirsiniz?")) {
                return;
            }
        }

        try {
            await payFromManagerSafe(selectedCompanyId, parseFloat(paymentAmount), selectedStoreId);
            alert("Ödəniş Admin kassasından uğurla çıxıldı! ✅");
            setShowPaymentModal(false);
            loadData(); // Refresh balances
        } catch (error) {
            console.error(error);
            alert(error.response?.data?.message || "Xəta baş verdi.");
        }
    };

    if (!canManage) {
        return <Container className="mt-5 text-center"><h3 className="text-danger">Bu səhifəyə giriş hüququnuz yoxdur!</h3></Container>;
    }

    // Seçilmiş mağazanın şirkətləri (Və ya qlobal şirkətlər)
    const filteredCompanies = companies.filter(c => {
        // storeId null-dırsa qlobaldır, hamı görə bilər. Yaxud bu mağazaya aiddirsə göstər.
        const cStoreId = c.store?.id || c.storeId;
        return !cStoreId || String(cStoreId) === String(selectedStoreId);
    });

    const totalAdminSafeBalance = Object.values(storeBalances).reduce((a, b) => a + b, 0);

    return (
        <Container className="mt-4">
            <div className="d-flex justify-content-between align-items-center mb-4">
                <h2 className="m-0 text-dark"><FaWallet className="me-2"/> Admin Kassası (Hesabatlar)</h2>
            </div>

            <Row className="mb-4">
                <Col md={4}>
                    <Card className="text-white bg-dark p-3 shadow-sm">
                        <h3>{formatCurrency(totalAdminSafeBalance)}</h3>
                        <h6>Ümumi Admin Kassası Balansı</h6>
                    </Card>
                </Col>
            </Row>

            <Card className="shadow-sm">
                <Card.Header className="bg-white fw-bold border-bottom">
                    Filiallar Üzrə Balanslar
                </Card.Header>
                <Card.Body className="p-0">
                    {loading ? (
                        <div className="text-center p-5"><Spinner animation="border" /></div>
                    ) : (
                        <Table responsive hover className="m-0 align-middle">
                            <thead className="bg-light">
                                <tr>
                                    <th className="px-3">Filial (Mağaza)</th>
                                    <th>Admin Kassasındakı Balans</th>
                                    <th className="text-end px-3">Əməliyyat</th>
                                </tr>
                            </thead>
                            <tbody>
                                {stores.map(st => (
                                    <tr key={st.id}>
                                        <td className="px-3 fw-bold text-primary">
                                            <FaBuilding className="me-2 text-muted"/> {st.name}
                                        </td>
                                        <td>
                                            <span className={`fw-bold ${storeBalances[st.id] > 0 ? 'text-success' : storeBalances[st.id] < 0 ? 'text-danger' : 'text-muted'}`}>
                                                {formatCurrency(storeBalances[st.id] || 0)}
                                            </span>
                                        </td>
                                        <td className="text-end px-3">
                                            <Button variant="outline-dark" size="sm" onClick={() => handleOpenPayment(st.id)}>
                                                <FaMoneyBillWave className="me-1"/> Şirkətə Ödəniş Et
                                            </Button>
                                        </td>
                                    </tr>
                                ))}
                                {stores.length === 0 && (
                                    <tr><td colSpan="3" className="text-center py-4 text-muted">Hələ heç bir mağaza yoxdur.</td></tr>
                                )}
                            </tbody>
                        </Table>
                    )}
                </Card.Body>
            </Card>

            <Card className="shadow-sm mt-4">
                <Card.Header className="bg-white fw-bold border-bottom">
                    Admin Kassası Əməliyyatları
                </Card.Header>
                <Card.Body className="p-0">
                    <Table responsive hover className="m-0 align-middle">
                        <thead className="bg-light">
                            <tr>
                                <th className="px-3">Tarix</th>
                                <th>Filial</th>
                                <th>Növ</th>
                                <th>Təsvir</th>
                                <th>İcraçı</th>
                                <th className="text-end px-3">Məbləğ</th>
                            </tr>
                        </thead>
                        <tbody>
                            {history.map(t => (
                                <tr key={t.id}>
                                    <td className="px-3 small">{t.date ? new Date(t.date).toLocaleString('az-AZ', { dateStyle: 'short', timeStyle: 'short' }) : '-'}</td>
                                    <td className="small">{t.store?.name || '-'}</td>
                                    <td>
                                        {t.type === 'DEPOSIT'
                                            ? <span className="badge bg-success">Kassadan transfer</span>
                                            : <span className="badge bg-dark">Şirkətə ödəniş</span>}
                                    </td>
                                    <td className="small">{t.description}</td>
                                    <td className="small text-muted">{t.userFullName || '-'}</td>
                                    <td className={`text-end px-3 fw-bold ${t.amount >= 0 ? 'text-success' : 'text-danger'}`}>
                                        {formatCurrency(t.amount)}
                                    </td>
                                </tr>
                            ))}
                            {!loading && history.length === 0 && (
                                <tr><td colSpan="6" className="text-center py-4 text-muted">
                                    Hələ əməliyyat yoxdur. Kassa səhifəsində "Kassa Transferi" ilə pul köçürün.
                                </td></tr>
                            )}
                        </tbody>
                    </Table>
                </Card.Body>
            </Card>

            {/* PAYMENT MODAL */}
            <Modal show={showPaymentModal} onHide={() => setShowPaymentModal(false)} centered>
                <Modal.Header closeButton className="bg-dark text-white">
                    <Modal.Title>Admin Kassasından Şirkətə Ödəniş</Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <div className="alert alert-light border mb-3">
                        Filialın Cari Balansı: <strong className="text-dark fs-5">{formatCurrency(storeBalances[selectedStoreId] || 0)}</strong>
                    </div>

                    <Form.Group className="mb-3">
                        <Form.Label>Şirkət Seçin</Form.Label>
                        <Form.Select value={selectedCompanyId} onChange={e => setSelectedCompanyId(e.target.value)}>
                            <option value="">-- Şirkət --</option>
                            {filteredCompanies.map(c => (
                                <option key={c.id} value={c.id}>{c.name} (Borc: {formatCurrency(c.currentDebt || 0)})</option>
                            ))}
                        </Form.Select>
                        {filteredCompanies.length === 0 && <Form.Text className="text-danger">Bu filiala aid şirkət tapılmadı.</Form.Text>}
                    </Form.Group>

                    <Form.Group>
                        <Form.Label>Ödənilən Məbləğ (AZN)</Form.Label>
                        <Form.Control type="number" placeholder="0.00" value={paymentAmount} onChange={e => setPaymentAmount(e.target.value)} />
                    </Form.Group>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowPaymentModal(false)}>Bağla</Button>
                    <Button variant="success" onClick={handlePaymentSubmit}>Ödənişi Təsdiqlə</Button>
                </Modal.Footer>
            </Modal>
        </Container>
    );
};

export default AdminSafePage;
