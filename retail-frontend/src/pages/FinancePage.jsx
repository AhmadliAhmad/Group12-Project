import React, { useEffect, useState, useMemo } from 'react';
import { Container, Table, Button, Modal, Form, Row, Col, Card, Badge, Spinner, InputGroup } from 'react-bootstrap';
import { FaWallet, FaArrowUp, FaArrowDown, FaPlus, FaMinus, FaStoreAlt, FaTrash, FaStore, FaCalendarAlt, FaUser, FaUserTie, FaTag, FaEdit } from 'react-icons/fa';

// API
import { getAllTransactions, createTransaction, deleteTransaction, updateTransaction, getManagerBalance, transferToManagerSafe } from '../api/financeService';
import { getAllStores } from '../api/storeService';
import { getCurrentUser } from '../api/authService';
import { getUsersByStore } from '../api/userService';
import { formatCurrency } from '../utils/currency';

const FinancePage = () => {
    const user = getCurrentUser();

    // --- ROL MƏNTİQİ ---
    const userRole = user?.role ? user.role.toUpperCase() : "";
    const isSuperAdmin = userRole === "ADMIN" || userRole === "ROLE_ADMIN";
    const isManager = userRole === "MANAGER" || userRole === "ROLE_MANAGER" || userRole === "MUDUR" || userRole === "ROLE_MUDUR";
    const canManage = isSuperAdmin || isManager;
    const canSelectWorker = isSuperAdmin || isManager;
    const canEditAndDelete = isSuperAdmin || userRole === "MANAGER" || userRole === "ROLE_MANAGER";

    // --- STATES ---
    const [transactions, setTransactions] = useState([]);
    const [stores, setStores] = useState([]);
    const [loading, setLoading] = useState(true);

    const hasMultipleStores = user?.managedStoreIds && user.managedStoreIds.length > 1;
    const showStoreDropdown = isSuperAdmin || hasMultipleStores;

    // Filterlər
    const defaultStore = isSuperAdmin ? 'all' : (hasMultipleStores ? user.managedStoreIds[0] : user.storeId);
    const [selectedStore, setSelectedStore] = useState(defaultStore);
    const [startDate, setStartDate] = useState('');
    const [endDate, setEndDate] = useState('');    

    // Satıcı Seçimi
    const [sellers, setSellers] = useState([]);
    const [selectedSellerId, setSelectedSellerId] = useState("");

    // Modal
    const [showModal, setShowModal] = useState(false);
    const [transactionType, setTransactionType] = useState('INCOME'); 
    const [formData, setFormData] = useState({ amount: "", description: "" });
    const [editingId, setEditingId] = useState(null);

    // Transfer Modal
    const [showTransferModal, setShowTransferModal] = useState(false);
    const [transferAmount, setTransferAmount] = useState("");

    // ✅ State: Xərc Kateqoriyası
    const [expenseCategory, setExpenseCategory] = useState("VARIABLE"); 

    useEffect(() => {
        loadData();
    }, []);

    const loadData = async () => {
        setLoading(true);
        try {
            const targetStoreId = selectedStore !== 'all' ? selectedStore : (isSuperAdmin ? null : user.storeId);
            const data = await getAllTransactions(targetStoreId);
            let txArray = [];
            if (Array.isArray(data)) txArray = data;
            else if (data && Array.isArray(data.data)) txArray = data.data;

            const sortedData = txArray.sort((a, b) => b.id - a.id);
            setTransactions(sortedData);

            if (showStoreDropdown) {
                const storesData = await getAllStores();
                let allStores = Array.isArray(storesData) ? storesData : (storesData?.data || []);
                if (!isSuperAdmin && hasMultipleStores) {
                    allStores = allStores.filter(s => user.managedStoreIds.includes(s.id));
                }
                setStores(allStores);
            }

            if (canSelectWorker) {
                try {
                    const users = await getUsersByStore();
                    setSellers(users);
                } catch (err) {
                    console.error("İşçilər yüklənmədi:", err);
                }
            }

        } catch (error) {
            console.error("Finance data error:", error);
        } finally {
            setLoading(false);
        }
    };

    // --- FILTER ---
    const filteredTransactions = useMemo(() => {
        return transactions.filter(t => {
            let storeMatch = true;
            const tStoreId = t.storeId || (t.store ? t.store.id : null);

            if (isSuperAdmin) {
                if (selectedStore !== 'all') {
                    storeMatch = tStoreId && String(tStoreId) === String(selectedStore);
                }
            } else if (hasMultipleStores) {
                storeMatch = tStoreId && String(tStoreId) === String(selectedStore);
            } else {
                storeMatch = true; 
            }

            let dateMatch = true;
            if (startDate || endDate) {
                const rawDate = t.date || t.createdAt;
                if (!rawDate) dateMatch = false; 
                else {
                    const d = new Date(rawDate);
                    const tDate = d.toISOString().split('T')[0];
                    if (startDate && tDate < startDate) dateMatch = false;
                    if (endDate && tDate > endDate) dateMatch = false;
                }
            }
            return storeMatch && dateMatch;
        });
    }, [transactions, selectedStore, startDate, endDate, isSuperAdmin, hasMultipleStores]);

    // --- SUMMARY ---
    const summary = useMemo(() => {
        let income = 0;
        let expense = 0;
        filteredTransactions.forEach(t => {
            const amount = parseFloat(t.amount);
            if (amount > 0) income += amount;
            else expense += Math.abs(amount);
        });
        return { totalIncome: income, totalExpense: expense, totalBalance: income - expense };
    }, [filteredTransactions]);

    // --- ACTIONS ---
    const handleOpenModal = (type) => {
        setTransactionType(type);
        setFormData({ amount: "", description: "" });
        setSelectedSellerId(""); 
        setExpenseCategory("VARIABLE"); // Default
        setEditingId(null);
        setShowModal(true);
    };

    // Yalnız əl ilə daxil edilmiş Mədaxil / Məxaric redaktə olunur (backend-dəki qayda ilə eyni).
    // Satış, alış, borc və transfer yazıları başqa məlumatlarla bağlıdır.
    const isEditable = (t) =>
        (t.type === 'INCOME' || t.type === 'EXPENSE') &&
        t.relatedEntityId == null &&
        !(t.description || '').startsWith('Mağaza ödənişi');

    const handleEdit = (t) => {
        setTransactionType(parseFloat(t.amount) > 0 ? 'INCOME' : 'EXPENSE');
        setFormData({ amount: Math.abs(t.amount).toString(), description: t.description || "" });
        setSelectedSellerId(t.user ? String(t.user.id) : ""); 
        setExpenseCategory(t.expenseCategory || "VARIABLE");
        setEditingId(t.id);
        setShowModal(true);
    };

    const handleSave = async () => {
        if (!formData.amount || parseFloat(formData.amount) <= 0) {
            alert("Məbləği düzgün daxil edin!");
            return;
        }

        let finalAmount = parseFloat(formData.amount);
        if (transactionType === 'EXPENSE') finalAmount = -Math.abs(finalAmount); 
        else finalAmount = Math.abs(finalAmount);

        const payload = {
            amount: finalAmount, 
            description: formData.description,
            type: transactionType,
            storeId: selectedStore !== 'all' ? selectedStore : user.storeId,
            sellerId: selectedSellerId ? parseInt(selectedSellerId) : null,
            expenseCategory: transactionType === 'EXPENSE' ? expenseCategory : null
        };

        try {
            if (editingId) {
                await updateTransaction(editingId, payload);
                alert("Əməliyyat uğurla yeniləndi! ✅");
            } else {
                await createTransaction(payload);
                alert("Əməliyyat uğurlu! ✅");
            }
            setShowModal(false);
            setEditingId(null);
            loadData(); 
        } catch (error) {
            console.error(error);
            alert(error.response?.data?.message || "Xəta baş verdi.");
        }
    };

    const handleTransferSave = async () => {
        if (!transferAmount || parseFloat(transferAmount) <= 0) {
            alert("Məbləği düzgün daxil edin!");
            return;
        }
        try {
            const targetStoreId = selectedStore !== 'all' ? selectedStore : user.storeId;
            await transferToManagerSafe(transferAmount, targetStoreId);
            alert("Müdürün kassasına uğurla köçürüldü! ✅");
            setShowTransferModal(false);
            setTransferAmount("");
            loadData();
        } catch (error) {
            console.error(error);
            alert(error.response?.data?.message || "Köçürmə zamanı xəta baş verdi.");
        }
    };

    const handleDelete = async (id) => {
        if (window.confirm("Silmək istədiyinizə əminsiniz?")) {
            try {
                await deleteTransaction(id);
                loadData();
            } catch (error) {
                alert("Silmək mümkün olmadı.");
            }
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
                <h2 className="m-0 text-primary"><FaWallet className="me-2"/> Kassa və Maliyyə</h2>
                <Badge bg="secondary">{startDate || endDate ? "Hesabat" : "Tarixçə"}</Badge>
            </div>

            {/* FILTER PANEL */}
            <div className="bg-light p-3 rounded mb-4 shadow-sm">
                <Row className="g-3 align-items-center">
                    {showStoreDropdown && (
                        <Col md={4}>
                            <InputGroup>
                                <InputGroup.Text className="bg-warning text-dark border-0 fw-bold">
                                    <FaStoreAlt className="me-2"/> Filial:
                                </InputGroup.Text>
                                <Form.Select value={selectedStore} onChange={(e) => setSelectedStore(e.target.value)} className="border-0 shadow-sm fw-bold">
                                    {isSuperAdmin && <option value="all">BÜTÜN KASSA (Ümumi)</option>}
                                    {stores.map(store => <option key={store.id} value={store.id}>{store.name}</option>)}
                                </Form.Select>
                            </InputGroup>
                        </Col>
                    )}
                    <Col md={showStoreDropdown ? 8 : 12}>
                        <div className="d-flex gap-2 justify-content-end">
                            <InputGroup style={{ maxWidth: '200px' }}>
                                <InputGroup.Text className="bg-white"><FaCalendarAlt className="text-muted"/></InputGroup.Text>
                                <Form.Control type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} />
                            </InputGroup>
                            <span className="align-self-center fw-bold text-muted">-</span>
                            <InputGroup style={{ maxWidth: '200px' }}>
                                <Form.Control type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} />
                            </InputGroup>
                            {(startDate || endDate) && <Button variant="outline-secondary" onClick={() => { setStartDate(''); setEndDate(''); }}>Sıfırla</Button>}
                        </div>
                    </Col>
                </Row>
            </div>

            {/* DASHBOARD */}
            <Row className="mb-4 g-3">
                <Col md={4}><Card className="text-white bg-primary p-3"><h3>{formatCurrency(summary.totalBalance)}</h3><h6>Əsas Balans</h6></Card></Col>
                <Col md={4}><Card className="text-white bg-success p-3"><h3>{formatCurrency(summary.totalIncome)}</h3><h6>Mədaxil</h6></Card></Col>
                <Col md={4}><Card className="text-white bg-danger p-3"><h3>{formatCurrency(summary.totalExpense)}</h3><h6>Məxaric</h6></Card></Col>
            </Row>

           {/* BUTTONS */}
            <div className="d-flex gap-3 mb-4 flex-wrap">
                {/* YALNIZ ADMIN MƏDAXİL EDƏ BİLƏR */}
                {isSuperAdmin && (
                    <Button variant="success" className="flex-grow-1 py-2" onClick={() => handleOpenModal('INCOME')}>
                        <FaPlus className="me-2"/> Mədaxil Et
                    </Button>
                )}
                {/* MƏXARİCİ İSƏ HƏM ADMIN, HƏM MUDUR EDƏ BİLƏR */}
                <Button variant="danger" className="flex-grow-1 py-2" onClick={() => handleOpenModal('EXPENSE')}>
                    <FaMinus className="me-2"/> Məxaric Et
                </Button>
                {/* ADMIN KASSASINA GÖNDƏR */}
                {canManage && (
                    <Button variant="dark" className="flex-grow-1 py-2" onClick={() => setShowTransferModal(true)}>
                        <FaWallet className="me-2"/> Kassa Transferi
                    </Button>
                )}
            </div>

            {/* TABLE */}
            {loading ? <div className="text-center py-5"><Spinner animation="border" variant="primary"/></div> : (
                <div className="bg-white p-3 rounded shadow-sm">
                    <h5 className="mb-3 text-muted border-bottom pb-2">Əməliyyat Siyahısı</h5>
                    <Table striped hover responsive className="align-middle">
                        <thead className="bg-light">
                            <tr>
                                <th>#</th>
                                <th>Növ</th>
                                <th>Məbləğ</th>
                                <th>Təsvir</th>
                                <th>Kateqoriya</th>
                                <th>İcraçı</th> 
                                <th>Tarix</th>
                                {isSuperAdmin && <th>Filial</th>}
                                {canEditAndDelete && <th>Əməliyyat</th>}
                            </tr>
                        </thead>
                        <tbody>
                            {filteredTransactions.map((t, index) => (
                                <tr key={t.id || index}>
                                    <td>{index + 1}</td>
                                    <td>
                                        {parseFloat(t.amount) > 0 
                                            ? <Badge bg="success"><FaArrowUp className="me-1"/> Mədaxil</Badge> 
                                            : <Badge bg="danger"><FaArrowDown className="me-1"/> Məxaric</Badge>
                                        }
                                    </td>
                                    <td className={parseFloat(t.amount) > 0 ? "text-success fw-bold" : "text-danger fw-bold"}>
                                        {parseFloat(t.amount) > 0 ? "+" : ""}{formatCurrency(t.amount)}
                                    </td>
                                    <td>{t.description || "-"}</td>
                                    
                                    {/* ✅ KATEQORİYA HİSSƏSİ (YENİLƏNDİ) */}
                                    <td>
                                        {t.expenseCategory === 'FIXED' && <Badge bg="dark">Sabit</Badge>}
                                        {t.expenseCategory === 'VARIABLE' && <Badge bg="info">Dəyişkən</Badge>}
                                        {t.expenseCategory === 'CREDIT' && <Badge bg="warning" text="dark">Nisyə</Badge>} {/* ✅ NİSYƏ */}
                                        {!t.expenseCategory && t.amount < 0 && <span className="text-muted small">-</span>}
                                    </td>

                                    <td className="text-muted small">
                                        <FaUser className="me-1"/>
                                        {t.user ? t.user.fullName : "Sistem"}
                                    </td>

                                    <td>{renderDate(t.date || t.createdAt)}</td>
                                    
                                    {isSuperAdmin && (
                                        <td className="text-muted small">
                                            <Badge bg="light" text="dark" className="border">
                                                <FaStore className="me-1"/>
                                                {t.store ? t.store.name : (t.storeName || "Filial")}
                                            </Badge>
                                        </td>
                                    )}

                                    {canEditAndDelete && (
                                        <td>
                                            {isEditable(t) && (
                                                <Button variant="outline-primary" size="sm" className="me-2" title="Redaktə et" onClick={() => handleEdit(t)}><FaEdit/></Button>
                                            )}
                                            <Button variant="outline-danger" size="sm" onClick={() => handleDelete(t.id)}><FaTrash/></Button>
                                        </td>
                                    )}
                                </tr>
                            ))}
                        </tbody>
                    </Table>
                </div>
            )}

            {/* MODAL */}
            <Modal show={showModal} onHide={() => setShowModal(false)} centered>
                <Modal.Header closeButton className={transactionType === 'INCOME' ? "bg-success text-white" : "bg-danger text-white"}>
                    <Modal.Title>
                        {transactionType === 'INCOME' ? "Mədaxil (Pul Girişi)" : "Məxaric (Xərc Çıxışı)"}
                    </Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group className="mb-3">
                            <Form.Label>Məbləğ (AZN)</Form.Label>
                            <Form.Control type="number" placeholder="0.00" value={formData.amount} onChange={(e) => setFormData({...formData, amount: e.target.value})} autoFocus />
                        </Form.Group>

                        {/* ✅ YENİLƏNMİŞ SEÇİM QUTUSU (3 SEÇİM) */}
                        {transactionType === 'EXPENSE' && (
                            <Form.Group className="mb-3 p-2 bg-light border rounded">
                                <Form.Label className="fw-bold text-danger"><FaTag className="me-1"/> Xərcin Növü</Form.Label>
                                <div className="d-flex flex-wrap gap-3">
                                    <Form.Check 
                                        type="radio" 
                                        label="Dəyişkən (Yemək, Kommunal)" 
                                        name="expCat" 
                                        checked={expenseCategory === 'VARIABLE'}
                                        onChange={() => setExpenseCategory('VARIABLE')}
                                    />
                                    <Form.Check 
                                        type="radio" 
                                        label="Sabit (Kirayə, Maaş)" 
                                        name="expCat"
                                        checked={expenseCategory === 'FIXED'}
                                        onChange={() => setExpenseCategory('FIXED')}
                                    />
                                    <Form.Check 
                                        type="radio" 
                                        label="Nisyə (Borc, Kredit)" 
                                        name="expCat"
                                        checked={expenseCategory === 'CREDIT'}
                                        onChange={() => setExpenseCategory('CREDIT')}
                                    />
                                </div>
                            </Form.Group>
                        )}

                        <Form.Group className="mb-3">
                            <Form.Label>Təsvir</Form.Label>
                            <Form.Control 
                                type="text" 
                                placeholder={transactionType === 'INCOME' ? "Məs: Satışdankənar gəlir..." : "Məs: Yemək pulu..."}
                                value={formData.description}
                                onChange={(e) => setFormData({...formData, description: e.target.value})}
                            />
                        </Form.Group>

                        {canSelectWorker && (
                            <Form.Group className="mb-3 p-2 bg-light border rounded">
                                <Form.Label className="fw-bold text-primary small">
                                    <FaUserTie className="me-1"/> Kim icra edir?
                                </Form.Label>
                                <Form.Select value={selectedSellerId} onChange={(e) => setSelectedSellerId(e.target.value)} size="sm">
                                    <option value="">-- Öz adıma (Mən) --</option>
                                    {sellers.map(s => <option key={s.id} value={s.id}>{s.fullName || s.username} ({s.role})</option>)}
                                </Form.Select>
                            </Form.Group>
                        )}

                        {showStoreDropdown && selectedStore !== 'all' && (
                            <div className="alert alert-warning py-2 small">
                                <strong>Diqqət:</strong> Bu əməliyyat {stores.find(s => String(s.id) === String(selectedStore))?.name} filialına yazılacaq.
                            </div>
                        )}
                    </Form>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowModal(false)}>Ləğv et</Button>
                    <Button variant={transactionType === 'INCOME' ? "success" : "danger"} onClick={handleSave}>Təsdiqlə</Button>
                </Modal.Footer>
            </Modal>

            {/* TRANSFER MODAL */}
            <Modal show={showTransferModal} onHide={() => setShowTransferModal(false)} centered>
                <Modal.Header closeButton className="bg-dark text-white">
                    <Modal.Title>Admin Kassasına Göndər</Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <Form.Group>
                        <Form.Label>Göndəriləcək Məbləğ (AZN)</Form.Label>
                        <Form.Control type="number" value={transferAmount} onChange={e => setTransferAmount(e.target.value)} autoFocus/>
                    </Form.Group>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowTransferModal(false)}>Bağla</Button>
                    <Button variant="dark" onClick={handleTransferSave}>Təsdiqlə</Button>
                </Modal.Footer>
            </Modal>

        </Container>
    );
};

export default FinancePage;
