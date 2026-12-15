import React, { useEffect, useState } from 'react';
import { Container, Table, Button, Modal, Form, Badge, Spinner, InputGroup, Row, Col } from 'react-bootstrap';
import { FaBuilding, FaPlus, FaFilter, FaSearch, FaEdit, FaTrash, FaStoreAlt, FaStore, FaMoneyBillWave, FaEye, FaHistory, FaUser, FaFileInvoiceDollar, FaArrowDown, FaArrowUp } from 'react-icons/fa';

// API və Servislər
import { getAllCompanies, createCompany, updateCompany, deleteCompany, payToCompany, getCompanyPayments, payFromManagerSafe } from '../api/companyService';
import { getAllPurchases } from '../api/purchaseService';
import { getAllStores } from '../api/storeService';
import { getCurrentUser } from '../api/authService';
import { formatCurrency } from '../utils/currency';

const CompanyList = () => {
    const user = getCurrentUser(); 

    // --- SƏLAHİYYƏT YOXLAMASI ---
    const isSuperAdmin = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN');
    const canManage = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || false);
    const canPay = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || false || user.role === 'MUDUR' || user.role === 'ROLE_MUDUR');

    // --- STATE-lər ---
    const [companies, setCompanies] = useState([]);
    const [stores, setStores] = useState([]);
    const [loading, setLoading] = useState(true);

    // Filterlər
    const [searchTerm, setSearchTerm] = useState('');
    const [selectedStore, setSelectedStore] = useState('all');
    const [filterStatus, setFilterStatus] = useState('all');

    // Modal və Form
    const [showModal, setShowModal] = useState(false);
    const [showPaymentModal, setShowPaymentModal] = useState(false);
    const [editingId, setEditingId] = useState(null);
    const [selectedCompany, setSelectedCompany] = useState(null);
    
    // --- TARİXÇƏ MODAL STATE-LƏRİ ---
    const [showHistoryModal, setShowHistoryModal] = useState(false);
    const [historyData, setHistoryData] = useState([]); 
    const [historyLoading, setHistoryLoading] = useState(false);

    // FORM DATA
    const [formData, setFormData] = useState({ 
        name: "", 
        phone: "", 
        description: "", 
        storeId: "",
        currentDebt: "" // ✅ YENİ: Borc sahəsi əlavə edildi
    });
    
    const [paymentData, setPaymentData] = useState({ amount: "", type: "PAYMENT" });

    useEffect(() => {
        loadData();
    }, []);

    // --- MƏLUMAT YÜKLƏNMƏSİ ---
    const loadData = async () => {
        setLoading(true);
        try {
            const data = await getAllCompanies();
            let compArray = Array.isArray(data) ? data : (data.data || []);
            setCompanies(compArray);

            if (user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN')) {
                const storesData = await getAllStores();
                if (Array.isArray(storesData)) setStores(storesData);
                else if (storesData?.data) setStores(storesData.data);
            }
        } catch (error) {
            console.error("Xəta:", error);
        } finally {
            setLoading(false);
        }
    };

    // --- FİLTER MƏNTİQİ ---
    const filteredCompanies = companies.filter(company => {
        let storeMatch = true;
        const cStoreId = company.storeId || (company.store ? company.store.id : null);

        if ((user.role === 'ADMIN' || user.role === 'ROLE_ADMIN') && selectedStore !== 'all') {
            storeMatch = cStoreId && String(cStoreId) === String(selectedStore);
        }

        let statusMatch = true;
        if (filterStatus === 'debtors') statusMatch = company.currentDebt > 0;
        if (filterStatus === 'clean') statusMatch = company.currentDebt <= 0 || !company.currentDebt;

        const searchLower = searchTerm.toLowerCase();
        const searchMatch = (company.name && company.name.toLowerCase().includes(searchLower)) || (company.phone && company.phone.includes(searchTerm));

        return storeMatch && statusMatch && searchMatch;
    });

    // --- TARİXÇƏNİ AÇMAQ ---
    const handleShowHistory = async (company) => {
        setSelectedCompany(company);
        setShowHistoryModal(true);
        setHistoryLoading(true);
        setHistoryData([]);

        try {
            const allPurchasesRaw = await getAllPurchases();
            const allPurchases = Array.isArray(allPurchasesRaw) ? allPurchasesRaw : (allPurchasesRaw.data || []);
            
            const companyPurchases = allPurchases
                .filter(p => p.supplierId === company.id)
                .map(p => ({
                    ...p,
                    operationType: 'PURCHASE',
                    sortDate: p.purchaseDate || p.createdAt || p.date,
                    displayAmount: p.totalAmount
                }));

            const paymentsRaw = await getCompanyPayments(company.id);
            const companyPayments = (Array.isArray(paymentsRaw) ? paymentsRaw : [])
                .map(pay => ({
                    ...pay,
                    operationType: 'PAYMENT',
                    sortDate: pay.date || pay.transactionDate || pay.createdAt,
                    displayAmount: Math.abs(pay.amount),
                    receiptCode: "ÖDƏNİŞ"
                }));

            const combined = [...companyPurchases, ...companyPayments].sort((a, b) => 
                new Date(b.sortDate) - new Date(a.sortDate)
            );

            setHistoryData(combined);
        } catch (error) {
            console.error("Tarixçə xətası:", error);
            alert("Tarixçəni yükləmək mümkün olmadı.");
        } finally {
            setHistoryLoading(false);
        }
    };

    // --- ACTIONS ---
    const handleOpenModal = (company = null) => {
        if (company) {
            setEditingId(company.id);
            setFormData({ 
                name: company.name, 
                phone: company.phone, 
                description: company.description || "",
                storeId: company.store ? company.store.id : "",
                currentDebt: company.currentDebt // ✅ YENİ: Mövcud borcu gətiririk
            });
        } else {
            setEditingId(null);
            setFormData({ name: "", phone: "", description: "", storeId: "", currentDebt: 0 });
        }
        setShowModal(true);
    };

    const handleSave = async () => {
        if (!formData.name.trim()) return alert("Şirkət adını daxil edin!");
        
        const payload = {
            name: formData.name,
            phone: formData.phone,
            description: formData.description,
            store: (isSuperAdmin && formData.storeId) ? { id: formData.storeId } : null,
            // 💡 YENİ: Yalnız Admin/Manager redaktə edirsə borcu göndər
            currentDebt: (canManage && editingId) ? parseFloat(formData.currentDebt) : null 
        };

        try {
            if (editingId) {
                await updateCompany(editingId, payload);
                alert("Yeniləndi! ✅");
            } else {
                await createCompany(payload);
                alert("Yaradıldı! ✅");
            }
            setShowModal(false);
            setEditingId(null);
            loadData();
        } catch (error) {
            alert("Xəta baş verdi.");
        }
    };

    const handleDelete = async (id) => {
        if (window.confirm("Silmək istədiyinizə əminsiniz?")) {
            try {
                await deleteCompany(id);
                loadData();
            } catch (error) {
                alert("Silmək mümkün olmadı.");
            }
        }
    };

    // Ödəniş Modalı Aç
    const handleOpenPayment = (company) => {
        setSelectedCompany(company);
        setPaymentData({ amount: "" });
        setShowPaymentModal(true);
    };

    // Ödənişi Təsdiqlə
    const handlePaymentSubmit = async () => {
        if (!paymentData.amount || parseFloat(paymentData.amount) <= 0) return alert("Məbləğ düzgün deyil!");
        
        try {
            await payToCompany(selectedCompany.id, parseFloat(paymentData.amount));
            alert("Ödəniş qeydə alındı! Əsas kassa qalığı azaldı. ✅");
            setShowPaymentModal(false);
            loadData(); 
        } catch (error) {
            console.error(error);
            alert("Xəta oldu. (Səlahiyyətiniz olmaya bilər)");
        }
    };

    const renderDate = (dateString) => {
        if (!dateString) return "-";
        const date = new Date(dateString);
        return `${date.toLocaleDateString('az-AZ')} ${date.toLocaleTimeString('az-AZ', {hour:'2-digit', minute:'2-digit'})}`;
    };

    return (
        <Container className="mt-4">
            <div className="d-flex justify-content-between align-items-center mb-4">
                <h2 className="m-0 text-primary"><FaBuilding className="me-2"/> Şirkətlər (Təchizatçılar)</h2>
                {canManage && (
                    <Button variant="success" onClick={() => handleOpenModal(null)}>
                        <FaPlus className="me-2"/> Yeni Şirkət
                    </Button>
                )}
            </div>

            {/* Filterlər */}
            <div className="bg-light p-3 rounded mb-4 shadow-sm">
                <Row className="g-3">
                    <Col md={4}>
                        <InputGroup>
                            <InputGroup.Text className="bg-white"><FaSearch/></InputGroup.Text>
                            <Form.Control placeholder="Axtarış..." value={searchTerm} onChange={(e) => setSearchTerm(e.target.value)}/>
                        </InputGroup>
                    </Col>
                    {user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN') && (
                        <Col md={4}>
                            <Form.Select value={selectedStore} onChange={(e) => setSelectedStore(e.target.value)}>
                                <option value="all">Bütün Filiallar</option>
                                {stores.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}
                            </Form.Select>
                        </Col>
                    )}
                    <Col md={(user.role === 'ADMIN' || user.role === 'ROLE_ADMIN') ? 4 : 8}>
                        <Form.Select value={filterStatus} onChange={(e) => setFilterStatus(e.target.value)}>
                            <option value="all">Hamısı</option>
                            <option value="debtors">Borcumuz Olanlar</option>
                            <option value="clean">Təmiz</option>
                        </Form.Select>
                    </Col>
                </Row>
            </div>

            {/* Cədvəl */}
            {loading ? <div className="text-center py-5"><Spinner animation="border"/></div> : (
                <div className="bg-white p-3 rounded shadow-sm">
                    <Table striped hover responsive className="align-middle">
                        <thead className="bg-light">
                            <tr>
                                <th>#</th>
                                <th>Şirkət Adı</th>
                                <th>Əlaqə</th>
                                {(user.role === 'ADMIN' || user.role === 'ROLE_ADMIN') && <th>Filial</th>}
                                <th>Borcumuz</th>
                                <th>Status</th>
                                <th className="text-center">Əməliyyatlar</th>
                            </tr>
                        </thead>
                        <tbody>
                            {filteredCompanies.map((c, index) => (
                                <tr key={c.id}>
                                    <td>{index + 1}</td>
                                    <td className="fw-bold">{c.name}</td>
                                    <td>{c.phone || "-"}</td>
                                    {(user.role === 'ADMIN' || user.role === 'ROLE_ADMIN') && <td><Badge bg="light" text="dark">{c.store?.name || "Filial"}</Badge></td>}
                                    <td className={c.currentDebt > 0 ? "text-danger fw-bold" : "text-success"}>{formatCurrency(c.currentDebt || 0)}</td>
                                    <td>{c.currentDebt > 0 ? <Badge bg="warning" text="dark">BORCLUYUQ</Badge> : <Badge bg="success">TƏMİZ</Badge>}</td>
                                    <td className="text-center">
                                        <div className="d-flex justify-content-center gap-1">
                                            
                                            {/* Ödəniş Düyməsi */}
                                            {canPay && (
                                                <Button variant="success" size="sm" onClick={() => handleOpenPayment(c)} title="Ödəniş Et">
                                                    <FaMoneyBillWave/> Ödə
                                                </Button>
                                            )}

                                            {/* Tarixçə */}
                                            <Button variant="info" size="sm" className="text-white" onClick={() => handleShowHistory(c)} title="Tarixçə">
                                                <FaEye/>
                                            </Button>
                                            
                                            {/* Redaktə */}
                                            {canManage && (
                                                <Button variant="outline-primary" size="sm" onClick={() => handleOpenModal(c)}><FaEdit/></Button>
                                            )}

                                            {/* Silmək */}
                                            {canManage && (
                                                <Button variant="outline-danger" size="sm" onClick={() => handleDelete(c.id)}><FaTrash/></Button>
                                            )}
                                        </div>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </Table>
                </div>
            )}

            {/* --- TARİXÇƏ MODALI --- */}
            <Modal show={showHistoryModal} onHide={() => setShowHistoryModal(false)} size="xl" centered>
                <Modal.Header closeButton>
                    <Modal.Title><FaHistory className="me-2 text-muted"/> Tarixçə: <strong>{selectedCompany?.name}</strong></Modal.Title>
                </Modal.Header>
                <Modal.Body style={{ maxHeight: '65vh', overflowY: 'auto' }}>
                    {historyLoading ? (
                        <div className="text-center py-5"><Spinner animation="border" variant="primary"/></div>
                    ) : historyData.length === 0 ? (
                        <div className="text-center py-5 text-muted"><FaFileInvoiceDollar className="fs-1 mb-3 opacity-25"/><p>Heç bir əməliyyat tapılmadı.</p></div>
                    ) : (
                        <Table striped bordered hover size="sm" className="align-middle">
                            <thead className="bg-light sticky-top" style={{top: 0}}>
                                <tr>
                                    <th>Növ</th>
                                    <th>Kod / Təsvir</th>
                                    <th>Tarix</th>
                                    <th>İcraçı</th>
                                    <th>Məbləğ</th>
                                </tr>
                            </thead>
                            <tbody>
                                {historyData.map((item, idx) => (
                                    <tr key={idx} className={item.operationType === 'PAYMENT' ? "table-success" : ""}>
                                        <td className="text-center">
                                            {item.operationType === 'PURCHASE' 
                                                ? <Badge bg="secondary"><FaArrowDown className="me-1"/> Mal Alışı</Badge>
                                                : <Badge bg="success"><FaArrowUp className="me-1"/> Biz Ödədik</Badge>
                                            }
                                        </td>
                                        <td className="fw-bold">{item.receiptCode || item.description || ("ID: " + item.id)}</td>
                                        <td>{renderDate(item.sortDate)}</td>
                                        <td className="text-muted small"><FaUser className="me-1"/>{item.user ? item.user.username : (item.userName || "-")}</td>
                                        <td className={item.operationType === 'PAYMENT' ? "text-success fw-bold" : "text-dark fw-bold"}>
                                            {item.operationType === 'PAYMENT' ? "-" : ""}{formatCurrency(item.displayAmount)}
                                        </td>
                                    </tr>
                                ))}
                            </tbody>
                        </Table>
                    )}
                </Modal.Body>
                <Modal.Footer><Button variant="secondary" onClick={() => setShowHistoryModal(false)}>Bağla</Button></Modal.Footer>
            </Modal>

            {/* --- CREATE / EDIT MODAL --- */}
            <Modal show={showModal} onHide={() => setShowModal(false)} centered>
                <Modal.Header closeButton><Modal.Title>{editingId ? "Yenilə" : "Yeni"}</Modal.Title></Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group className="mb-3"><Form.Label>Ad</Form.Label><Form.Control value={formData.name} onChange={e => setFormData({...formData, name: e.target.value})} autoFocus/></Form.Group>
                        <Form.Group className="mb-3"><Form.Label>Telefon</Form.Label><Form.Control value={formData.phone} onChange={e => setFormData({...formData, phone: e.target.value})}/></Form.Group>
                        <Form.Group className="mb-3"><Form.Label>Qeyd</Form.Label><Form.Control value={formData.description} onChange={e => setFormData({...formData, description: e.target.value})}/></Form.Group>
                        {(user.role === 'ADMIN' || user.role === 'ROLE_ADMIN') && (
                            <Form.Group className="mb-3"><Form.Label>Filial</Form.Label>
                                <Form.Select value={formData.storeId} onChange={e => setFormData({...formData, storeId: e.target.value})}>
                                    <option value="">Seçin...</option>{stores.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}
                                </Form.Select>
                            </Form.Group>
                        )}

                        {/* 💡 YENİ: MANUAL BORC DÜZƏLİŞİ (Admin və Menecer Redaktə Rejimi) */}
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
                                        * Borcu əl ilə dəyişmək hesabatlarda uyğunsuzluq yarada bilər. Yalnız zəruri hallarda istifadə edin.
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
                <Modal.Header closeButton className="bg-success text-white"><Modal.Title>Ödəniş Et</Modal.Title></Modal.Header>
                <Modal.Body>
                    <div className="alert alert-light border text-center mb-3">
                        <div className="text-muted">Şirkət: <strong>{selectedCompany?.name}</strong></div>
                        <div className="mt-2">Cari Borc: <strong className="text-danger">{formatCurrency(selectedCompany?.currentDebt || 0)}</strong></div>
                    </div>

                    <Form.Group><Form.Label className="fw-bold">Ödənilən Məbləğ (AZN)</Form.Label><Form.Control type="number" value={paymentData.amount} onChange={e => setPaymentData({...paymentData, amount: e.target.value})} autoFocus className="form-control-lg" placeholder="0.00"/></Form.Group>
                </Modal.Body>
                <Modal.Footer><Button variant="secondary" onClick={() => setShowPaymentModal(false)}>Bağla</Button><Button variant="success" onClick={handlePaymentSubmit}>Təsdiqlə</Button></Modal.Footer>
            </Modal>
        </Container>
    );
};

export default CompanyList;
