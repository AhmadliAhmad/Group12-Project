import React, { useEffect, useState } from 'react';
import { Container, Table, Button, Modal, Form, Badge, Spinner, InputGroup, Row, Col } from 'react-bootstrap';
import { FaUserPlus, FaUserTie, FaFilter, FaSearch, FaEdit, FaTrash, FaEye, FaStoreAlt, FaStore, FaMoneyBillWave, FaHistory, FaFileInvoiceDollar, FaUser } from 'react-icons/fa';
import { getAllCustomers, createCustomer, updateCustomer, deleteCustomer, payCustomerDebt, getCustomerHistory } from '../api/customerService';
import { getAllStores } from '../api/storeService';
import { getCurrentUser } from '../api/authService';
import { formatCurrency } from '../utils/currency';

const CustomerList = () => {
    const user = getCurrentUser(); 
    const isSuperAdmin = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN'); 
    const canManage = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || false);
    const canTakePayment = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || user.role === 'MUDUR' || false || user.role === 'ROLE_MUDUR');

    const [customers, setCustomers] = useState([]);
    const [stores, setStores] = useState([]); 
    const [loading, setLoading] = useState(true);
    
    // Modallar
    const [showModal, setShowModal] = useState(false);
    const [showPaymentModal, setShowPaymentModal] = useState(false);
    const [showHistoryModal, setShowHistoryModal] = useState(false);
    
    // Data States
    const [selectedCustomer, setSelectedCustomer] = useState(null);
    const [customerHistory, setCustomerHistory] = useState([]);
    const [historyLoading, setHistoryLoading] = useState(false);

    // Filterlər
    const [filterStatus, setFilterStatus] = useState('all'); 
    const [selectedStore, setSelectedStore] = useState('all'); 
    const [searchTerm, setSearchTerm] = useState('');

    // Form State
    const [editingId, setEditingId] = useState(null);
    const [formData, setFormData] = useState({ 
        fullName: "", 
        phoneNumber: "", 
        currentDebt: "" // ✅ YENİ: Borc sahəsi
    });

    const [paymentData, setPaymentData] = useState({ customerId: null, amount: "", customerName: "", currentDebt: 0 });

    useEffect(() => {
        loadData();
    }, []);

    const loadData = async () => {
        setLoading(true);
        try {
            const customersData = await getAllCustomers();
            setCustomers(Array.isArray(customersData) ? customersData : (customersData.data || []));

            if (isSuperAdmin) {
                const storesData = await getAllStores();
                setStores(Array.isArray(storesData) ? storesData : (storesData.data || []));
            }
        } catch (error) {
            console.error("Xəta:", error);
        } finally {
            setLoading(false);
        }
    };

    // Filter Logic
    const filteredCustomers = customers.filter(c => {
        let storeMatch = true;
        if (isSuperAdmin && selectedStore !== 'all') {
            storeMatch = c.store && String(c.store.id) === String(selectedStore);
        }
        
        let statusMatch = true;
        if (filterStatus === 'debtors') statusMatch = c.currentDebt > 0;
        if (filterStatus === 'clean') statusMatch = c.currentDebt <= 0 || !c.currentDebt;

        const searchLower = searchTerm.toLowerCase();
        const searchMatch = (c.fullName && c.fullName.toLowerCase().includes(searchLower)) || 
                            (c.phoneNumber && c.phoneNumber.includes(searchTerm));

        return storeMatch && statusMatch && searchMatch;
    });

    // --- ACTIONS ---
    const handleOpenModal = (customer = null) => {
        if (customer) {
            setEditingId(customer.id);
            setFormData({ 
                fullName: customer.fullName, 
                phoneNumber: customer.phoneNumber,
                currentDebt: customer.currentDebt // ✅ YENİ: Mövcud borcu gətiririk
            });
        } else {
            setEditingId(null);
            setFormData({ fullName: "", phoneNumber: "", currentDebt: 0 });
        }
        setShowModal(true);
    };

    const handleSave = async () => {
        if (!formData.fullName.trim() || formData.phoneNumber.length < 5) return alert("Ad və Nömrəni düzgün daxil edin!");

        const payload = {
            fullName: formData.fullName,
            phoneNumber: formData.phoneNumber,
            // 💡 YENİ: Yalnız canManage redaktə edirsə borcu göndər
            currentDebt: (canManage && editingId) ? parseFloat(formData.currentDebt) : null 
        };

        try {
            if (editingId) {
                await updateCustomer(editingId, payload);
                alert("Müştəri yeniləndi! ✅");
            } else {
                await createCustomer(payload);
                alert("Yeni müştəri əlavə olundu! ✅");
            }
            setShowModal(false);
            loadData(); 
        } catch (error) {
            alert("Xəta baş verdi.");
        }
    };

    const handleDelete = async (id) => {
        if (window.confirm("Bu müştərini silmək istədiyinizə əminsiniz?")) {
            try {
                await deleteCustomer(id);
                loadData();
            } catch (error) {
                alert("Silmək mümkün olmadı.");
            }
        }
    };

    const handleOpenPayment = (c) => {
        setPaymentData({ customerId: c.id, amount: "", customerName: c.fullName, currentDebt: c.currentDebt || 0 });
        setShowPaymentModal(true);
    };

    const handlePaymentSubmit = async () => {
        if (!paymentData.amount || parseFloat(paymentData.amount) <= 0) return alert("Məbləğ düzgün deyil!");
        try {
            await payCustomerDebt(paymentData.customerId, parseFloat(paymentData.amount));
            alert("Ödəniş qəbul edildi! ✅");
            setShowPaymentModal(false);
            loadData();
        } catch (error) {
            alert("Xəta oldu.");
        }
    };

    const handleShowHistory = async (customer) => {
        setSelectedCustomer(customer);
        setShowHistoryModal(true);
        setHistoryLoading(true);
        setCustomerHistory([]);
        try {
            const historyData = await getCustomerHistory(customer.id);
            setCustomerHistory(historyData);
        } catch (error) {
            alert("Tarixçə xətası.");
        } finally {
            setHistoryLoading(false);
        }
    };

    // Helper: Tarix Formatı
    const renderDate = (dateString) => {
        if (!dateString) return "-";
        const date = new Date(dateString);
        return `${date.toLocaleDateString('az-AZ')} ${date.toLocaleTimeString('az-AZ', {hour:'2-digit', minute:'2-digit'})}`;
    };

    return (
        <Container className="mt-4">
            <div className="d-flex justify-content-between align-items-center mb-4">
                <h2 className="text-primary"><FaUserTie className="me-2"/> Müştəri Bazası</h2>
                <Button variant="success" onClick={() => handleOpenModal(null)}><FaUserPlus className="me-2"/> Yeni Müştəri</Button>
            </div>

            {/* FİLTERLƏR */}
            <div className="bg-light p-3 rounded mb-4 shadow-sm">
                <Row className="g-3">
                    <Col md={4}><InputGroup><InputGroup.Text className="bg-white"><FaSearch/></InputGroup.Text><Form.Control placeholder="Axtarış..." value={searchTerm} onChange={e => setSearchTerm(e.target.value)}/></InputGroup></Col>
                    {isSuperAdmin && <Col md={4}><Form.Select value={selectedStore} onChange={e => setSelectedStore(e.target.value)}><option value="all">Bütün Filiallar</option>{stores.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}</Form.Select></Col>}
                    <Col md={isSuperAdmin ? 4 : 8}><Form.Select value={filterStatus} onChange={e => setFilterStatus(e.target.value)}><option value="all">Hamısı</option><option value="debtors">Borclular</option><option value="clean">Təmiz</option></Form.Select></Col>
                </Row>
            </div>

            {/* CƏDVƏL */}
            {!loading && (
                <Table striped hover responsive className="align-middle bg-white shadow-sm">
                    <thead className="bg-light">
                        <tr><th>#</th><th>Ad Soyad</th><th>Telefon</th>{isSuperAdmin && <th>Filial</th>}<th>Cari Borc</th><th>Status</th><th className="text-center">Əməliyyatlar</th></tr>
                    </thead>
                    <tbody>
                        {filteredCustomers.map((c, index) => (
                            <tr key={c.id}>
                                <td>{index + 1}</td>
                                <td className="fw-bold">{c.fullName}</td>
                                <td>{c.phoneNumber}</td>
                                {isSuperAdmin && <td><Badge bg="light" text="dark">{c.store?.name || "Filial"}</Badge></td>}
                                <td className={c.currentDebt > 0 ? "text-danger fw-bold" : "text-success"}>{formatCurrency(c.currentDebt)}</td>
                                <td>{c.currentDebt > 0 ? <Badge bg="warning" text="dark">Borclu</Badge> : <Badge bg="success">Təmiz</Badge>}</td>
                                <td className="text-center">
                                    <div className="d-flex justify-content-center gap-1">
                                        {canTakePayment && c.currentDebt > 0 && <Button variant="success" size="sm" onClick={() => handleOpenPayment(c)}><FaMoneyBillWave/></Button>}
                                        <Button variant="info" size="sm" className="text-white" onClick={() => handleShowHistory(c)}><FaEye/></Button>
                                        <Button variant="outline-primary" size="sm" onClick={() => handleOpenModal(c)}><FaEdit/></Button>
                                        {canManage && <Button variant="outline-danger" size="sm" onClick={() => handleDelete(c.id)}><FaTrash/></Button>}
                                    </div>
                                </td>
                            </tr>
                        ))}
                    </tbody>
                </Table>
            )}

            {/* --- CREATE / EDIT MODAL --- */}
            <Modal show={showModal} onHide={() => setShowModal(false)} centered>
                <Modal.Header closeButton><Modal.Title>{editingId ? "Məlumatları Yenilə" : "Yeni Müştəri"}</Modal.Title></Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group className="mb-3"><Form.Label>Ad və Soyad</Form.Label><Form.Control value={formData.fullName} onChange={e => setFormData({...formData, fullName: e.target.value})} autoFocus/></Form.Group>
                        <Form.Group className="mb-3"><Form.Label>Telefon</Form.Label><Form.Control value={formData.phoneNumber} onChange={e => setFormData({...formData, phoneNumber: e.target.value})}/></Form.Group>
                        
                        {/* 💡 YENİ: MANUAL BORC DÜZƏLİŞİ (Admin/Manager) */}
                        {canManage && editingId && (
                            <div className="p-3 bg-light border rounded mt-3 border-danger">
                                <Form.Group>
                                    <Form.Label className="text-danger fw-bold d-flex justify-content-between align-items-center">
                                        <span>Manual Borc Düzəlişi (Admin)</span>
                                        <Badge bg="danger">DİQQƏT</Badge>
                                    </Form.Label>
                                    <Form.Control 
                                        type="number" 
                                        value={formData.currentDebt} 
                                        onChange={e => setFormData({...formData, currentDebt: e.target.value})}
                                        className="fw-bold text-danger border-danger"
                                    />
                                    <Form.Text className="text-muted small">
                                        * Borcu əl ilə dəyişmək hesabatlarda uyğunsuzluq yarada bilər.
                                    </Form.Text>
                                </Form.Group>
                            </div>
                        )}
                    </Form>
                </Modal.Body>
                <Modal.Footer><Button variant="secondary" onClick={() => setShowModal(false)}>Ləğv</Button><Button variant="primary" onClick={handleSave}>Yadda Saxla</Button></Modal.Footer>
            </Modal>

            {/* --- ÖDƏNİŞ MODALI --- */}
            <Modal show={showPaymentModal} onHide={() => setShowPaymentModal(false)} centered>
                <Modal.Header closeButton className="bg-success text-white"><Modal.Title>Ödəniş Qəbul Et</Modal.Title></Modal.Header>
                <Modal.Body>
                    <div className="alert alert-light border text-center mb-3">
                        <div className="text-muted">Müştəri: <strong>{paymentData.customerName}</strong></div>
                        <div className="mt-2">Cari Borc: <strong className="text-danger">{formatCurrency(paymentData.currentDebt)}</strong></div>
                    </div>
                    <Form.Group><Form.Label className="fw-bold">Ödənilən Məbləğ (AZN)</Form.Label><Form.Control type="number" value={paymentData.amount} onChange={e => setPaymentData({...paymentData, amount: e.target.value})} autoFocus className="form-control-lg"/></Form.Group>
                </Modal.Body>
                <Modal.Footer><Button variant="secondary" onClick={() => setShowPaymentModal(false)}>Ləğv</Button><Button variant="success" onClick={handlePaymentSubmit}>Təsdiqlə</Button></Modal.Footer>
            </Modal>

            {/* --- TARİXÇƏ MODALI --- */}
            <Modal show={showHistoryModal} onHide={() => setShowHistoryModal(false)} size="xl" centered>
                <Modal.Header closeButton><Modal.Title><FaHistory className="me-2 text-muted"/> Müştəri: <strong>{selectedCustomer?.fullName}</strong></Modal.Title></Modal.Header>
                <Modal.Body style={{ maxHeight: '65vh', overflowY: 'auto' }}>
                    {historyLoading ? <div className="text-center py-5"><Spinner animation="border"/></div> : (
                        <Table striped bordered hover size="sm" className="align-middle">
                            <thead className="bg-light sticky-top" style={{top: 0}}>
                                <tr><th>Kod</th><th>Tarix</th><th>Növ</th><th>İcraçı</th><th>Borc Yaradan</th><th>Borc Silən</th></tr>
                            </thead>
                            <tbody>
                                {customerHistory.map((item, idx) => (
                                    <tr key={idx} className={item.type === 'ÖDƏNİŞ' ? 'table-success' : ''}>
                                        <td className="small">{item.code}</td>
                                        <td>{renderDate(item.date)}</td>
                                        <td>{item.type === 'SATIŞ' ? <Badge bg="primary">SATIŞ</Badge> : <Badge bg="success">ÖDƏNİŞ</Badge>}</td>
                                        <td className="small"><FaUser className="me-1"/>{item.executor}</td>
                                        <td className="fw-bold">{item.type === 'SATIŞ' ? formatCurrency(item.totalAmount) : "-"}</td>
                                        <td className="fw-bold text-success">{(item.type === 'SATIŞ' && item.paidAmount > 0) ? formatCurrency(item.paidAmount) : (item.type === 'ÖDƏNİŞ' ? formatCurrency(item.paidAmount) : "-")}</td>
                                    </tr>
                                ))}
                            </tbody>
                        </Table>
                    )}
                </Modal.Body>
                <Modal.Footer><Button variant="secondary" onClick={() => setShowHistoryModal(false)}>Bağla</Button></Modal.Footer>
            </Modal>
        </Container>
    );
};

export default CustomerList;
