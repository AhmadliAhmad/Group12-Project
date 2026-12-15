import React, { useEffect, useState } from 'react';
import { Container, Table, Button, Modal, Form, Badge, Row, Col, Spinner, Card, InputGroup } from 'react-bootstrap';
import { FaBoxOpen, FaPlus, FaTrash, FaHistory, FaArrowDown, FaArrowUp, FaUser, FaEdit, FaCalculator, FaMoneyBillWave, FaSearch } from 'react-icons/fa';

// API
import { getAllProducts, createProduct, deleteProduct, getProductHistory, updateProduct } from '../api/productService';
import { getAllStores } from '../api/storeService';
import { getCurrentUser } from '../api/authService';
import { formatCurrency } from '../utils/currency';

const ProductList = () => {
    const user = getCurrentUser(); 
    // 💡 YENİ YOXLA: Admin və ya Manager
    const canManage = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || false);

    // --- STATE-lər ---
    const [products, setProducts] = useState([]);
    const [loading, setLoading] = useState(true);
    
    // ✅ YENİ: Axtarış State-i
    const [searchTerm, setSearchTerm] = useState("");

    const isSuperAdmin = user?.role === 'ADMIN' || user?.role === 'ROLE_ADMIN';
    const hasMultipleStores = user?.managedStoreIds && user.managedStoreIds.length > 1;
    const showStoreDropdown = isSuperAdmin || hasMultipleStores;

    // Filter State
    const [stores, setStores] = useState([]);
    const defaultStore = isSuperAdmin ? "" : (hasMultipleStores ? String(user.managedStoreIds[0]) : "");
    const [selectedStore, setSelectedStore] = useState(defaultStore);

    // Create/Edit Modal State
    const [showModal, setShowModal] = useState(false);
    const [editingId, setEditingId] = useState(null);
    
    const [formData, setFormData] = useState({
        name: "",
        barcode: "",
        stockQuantity: 0,
        purchasePrice: "" 
    });

    // History Modal State
    const [showHistoryModal, setShowHistoryModal] = useState(false);
    const [selectedProduct, setSelectedProduct] = useState(null);
    const [historyData, setHistoryData] = useState([]);
    const [historyLoading, setHistoryLoading] = useState(false);

    useEffect(() => {
        loadInitialData();
    }, []);

    const loadInitialData = async () => {
        setLoading(true);
        try {
            if (showStoreDropdown) {
                const storesData = await getAllStores();
                let allStores = Array.isArray(storesData) ? storesData : (storesData?.data || []);
                if (!isSuperAdmin && hasMultipleStores) {
                    allStores = allStores.filter(s => user.managedStoreIds.includes(s.id));
                }
                setStores(allStores);
            }
            
            await loadProducts(defaultStore === "" ? null : defaultStore); 
        } catch (error) {
            console.error("Data error:", error);
        } finally {
            setLoading(false);
        }
    };

    const loadProducts = async (storeId = null) => {
        try {
            const data = await getAllProducts(storeId);
            if (Array.isArray(data)) setProducts(data);
            else if (data?.data) setProducts(data.data);
            else setProducts([]);
        } catch (error) {
            console.error("Məhsullar yüklənmədi", error);
        }
    };

    // ✅ YENİ: AXTARIŞ MƏNTİQİ (Ad və ya Barkod)
    const filteredProducts = products.filter(p => 
        (p.name?.toLowerCase() || "").includes(searchTerm.toLowerCase()) ||
        (p.barcode || "").includes(searchTerm)
    );

    const handleFilterChange = (e) => {
        const storeId = e.target.value;
        setSelectedStore(storeId);
        loadProducts(storeId === "" ? null : storeId);
    };

    const handleOpenModal = (product = null) => {
        if (product) {
            setEditingId(product.id);
            setFormData({
                name: product.name,
                barcode: product.barcode || "",
                stockQuantity: product.stockQuantity,
                purchasePrice: product.purchasePrice || product.lastBuyPrice || 0
            });
        } else {
            setEditingId(null);
            setFormData({ name: "", barcode: "", stockQuantity: 0, purchasePrice: "" });
        }
        setShowModal(true);
    };

    const handleSave = async () => {
        if (!formData.name) {
            alert("Məhsul adı mütləqdir!");
            return;
        }

        const payload = { 
            name: formData.name,
            barcode: formData.barcode,
            stockQuantity: canManage ? parseInt(formData.stockQuantity) : (editingId ? formData.stockQuantity : 0),
            purchasePrice: canManage ? parseFloat(formData.purchasePrice) : (editingId ? formData.purchasePrice : 0),
            sellPrice: 0 
        };

        try {
            if (editingId) {
                await updateProduct(editingId, payload);
                alert("Məhsul yeniləndi! ✅");
            } else {
                await createProduct(payload);
                alert("Məhsul əlavə olundu! ✅");
            }
            setShowModal(false);
            loadProducts(selectedStore === "" ? null : selectedStore);
        } catch (error) {
            alert("Xəta baş verdi! (Barkod təkrarlanır ola bilər)");
        }
    };

    const handleDelete = async (id) => {
        if (window.confirm("Silmək istədiyinizə əminsiniz?")) {
            await deleteProduct(id);
            loadProducts(selectedStore === "" ? null : selectedStore);
        }
    };

    const handleShowHistory = async (product) => {
        setSelectedProduct(product);
        setShowHistoryModal(true);
        setHistoryLoading(true);
        setHistoryData([]); 

        try {
            const data = await getProductHistory(product.id);
            setHistoryData(data);
        } catch (error) {
            console.error("Tarixçə xətası:", error);
            alert("Tarixçəni yükləmək mümkün olmadı.");
        } finally {
            setHistoryLoading(false);
        }
    };

    const renderDate = (dateString) => {
        if (!dateString) return "-";
        const date = new Date(dateString);
        return `${date.toLocaleDateString('az-AZ')} ${date.toLocaleTimeString('az-AZ', {hour:'2-digit', minute:'2-digit'})}`;
    };

    // ✅ Statistika (Filtered products üzərindən hesablanır ki, axtarışa uyğun dəyişsin)
    const totalStock = filteredProducts.reduce((sum, product) => sum + (Number(product.stockQuantity) || 0), 0);
    const totalValue = filteredProducts.reduce((sum, product) => {
        const price = Number(product.purchasePrice || product.lastBuyPrice || 0);
        const qty = Number(product.stockQuantity || 0);
        return sum + (price * qty);
    }, 0);

    return (
        <Container className="mt-4">
            
            {/* STATİSTİKA KARTLARI (YALNIZ ADMIN) */}
            {canManage && (
                <Row className="mb-4">
                    <Col md={6} lg={4}>
                        <Card className="shadow-sm border-0 bg-primary text-white mb-3">
                            <Card.Body className="d-flex align-items-center justify-content-between">
                                <div>
                                    <h6 className="opacity-75 mb-1">Ümumi Stok (Ədəd)</h6>
                                    <h3 className="fw-bold mb-0">{totalStock}</h3>
                                </div>
                                <FaCalculator size={40} className="opacity-50"/>
                            </Card.Body>
                        </Card>
                    </Col>
                    <Col md={6} lg={4}>
                        <Card className="shadow-sm border-0 bg-success text-white mb-3">
                            <Card.Body className="d-flex align-items-center justify-content-between">
                                <div>
                                    <h6 className="opacity-75 mb-1">Ümumi Anbar Dəyəri</h6>
                                    <h3 className="fw-bold mb-0">{formatCurrency(totalValue)}</h3>
                                </div>
                                <FaMoneyBillWave size={40} className="opacity-50"/>
                            </Card.Body>
                        </Card>
                    </Col>
                </Row>
            )}

            {/* --- Başlıq --- */}
            <div className="d-flex justify-content-between align-items-center mb-3">
                <h2 className="m-0"><FaBoxOpen className="me-2"/> Anbar</h2>
                <Button variant="primary" onClick={() => handleOpenModal(null)}>
                    <FaPlus className="me-2"/> Yeni Məhsul
                </Button>
            </div>

            {/* ✅ YENİ: FILTER & AXTARIŞ PANELI */}
            <Card className="mb-4 shadow-sm bg-light border-0">
                <Card.Body className="p-3">
                    <Row className="g-3">
                        {/* 1. AXTARIŞ INPUTU */}
                        <Col md={6}>
                            <InputGroup>
                                <InputGroup.Text className="bg-white border-end-0"><FaSearch className="text-muted"/></InputGroup.Text>
                                <Form.Control 
                                    placeholder="Məhsul adı və ya Barkod axtar..." 
                                    value={searchTerm}
                                    onChange={(e) => setSearchTerm(e.target.value)}
                                    className="border-start-0"
                                />
                            </InputGroup>
                        </Col>

                        {/* 2. MAĞAZA SEÇİMİ */}
                        {showStoreDropdown && (
                            <Col md={6}>
                                <Form.Select 
                                    value={selectedStore}
                                    onChange={handleFilterChange}
                                >
                                    {isSuperAdmin && <option value="">🌐 Bütün Filiallar (Hamısı)</option>}
                                    {stores.map(store => (
                                        <option key={store.id} value={store.id}>{store.name}</option>
                                    ))}
                                </Form.Select>
                            </Col>
                        )}
                    </Row>
                </Card.Body>
            </Card>

            {/* --- CƏDVƏL (FilteredProducts istifadə edirik) --- */}
            {loading ? (
                <div className="text-center py-5"><Spinner animation="border" variant="primary"/></div>
            ) : (
                <Table striped bordered hover responsive className="shadow-sm align-middle bg-white">
                    <thead className="bg-dark text-white">
                        <tr>
                            <th>#</th>
                            <th>Məhsul Adı</th>
                            <th>Barkod</th>
                            <th>Filial</th>
                            <th>Stok</th>
                            {canManage && <th>Maya Dəyəri</th>}
                            <th className="text-center">Əməliyyat</th>
                        </tr>
                    </thead>
                    <tbody>
                        {filteredProducts.length > 0 ? (
                            filteredProducts.map((p, index) => (
                                <tr key={p.id}>
                                    <td>{index + 1}</td>
                                    <td className="fw-bold">{p.name}</td>
                                    <td>{p.barcode || "-"}</td>
                                    <td className="text-primary fw-bold">{p.store ? p.store.name : "Baş Anbar"}</td>
                                    <td><Badge bg={p.stockQuantity > 5 ? "success" : "danger"}>{p.stockQuantity} ədəd</Badge></td>
                                    
                                    {canManage && (
                                        <td className="text-muted">{formatCurrency(p.purchasePrice || p.lastBuyPrice)}</td>
                                    )}

                                    <td className="text-center">
                                        <div className="d-flex justify-content-center gap-2">
                                            <Button variant="info" size="sm" className="text-white" onClick={() => handleShowHistory(p)} title="Hərəkət Tarixçəsi">
                                                <FaHistory/>
                                            </Button>
                                            
                                            <Button variant="outline-primary" size="sm" onClick={() => handleOpenModal(p)} title="Düzəliş et">
                                                <FaEdit/>
                                            </Button>

                                            {canManage && (
                                                <Button variant="danger" size="sm" onClick={() => handleDelete(p.id)} title="Sil">
                                                    <FaTrash/>
                                                </Button>
                                            )}
                                        </div>
                                    </td>
                                </tr>
                            ))
                        ) : (
                            <tr><td colSpan={canManage ? 7 : 6} className="text-center py-4 text-muted">Heç bir məhsul tapılmadı.</td></tr>
                        )}
                    </tbody>
                </Table>
            )}

            {/* MODALLAR (Eyni qalır) */}
            <Modal show={showModal} onHide={() => setShowModal(false)} centered>
                <Modal.Header closeButton>
                    <Modal.Title>{editingId ? "Məhsulu Düzəlt" : "Yeni Məhsul"}</Modal.Title>
                </Modal.Header>
                <Modal.Body>
                    <Form>
                        <Form.Group className="mb-3">
                            <Form.Label>Məhsulun Adı</Form.Label>
                            <Form.Control type="text" value={formData.name} onChange={(e) => setFormData({...formData, name: e.target.value})} autoFocus />
                        </Form.Group>
                        <Form.Group className="mb-3">
                            <Form.Label>Barkod</Form.Label>
                            <Form.Control type="text" value={formData.barcode} onChange={(e) => setFormData({...formData, barcode: e.target.value})} />
                        </Form.Group>

                        {canManage && (
                            <>
                                <Form.Group className="mb-3">
                                    <Form.Label>Maya Dəyəri (Alış)</Form.Label>
                                    <Form.Control type="number" value={formData.purchasePrice} onChange={(e) => setFormData({...formData, purchasePrice: e.target.value})} />
                                </Form.Group>
                                <Form.Group className="mb-3">
                                    <Form.Label>Stok Miqdarı</Form.Label>
                                    <Form.Control type="number" value={formData.stockQuantity} onChange={(e) => setFormData({...formData, stockQuantity: e.target.value})} />
                                    {editingId && <Form.Text className="text-muted">Diqqət: Stoku əl ilə dəyişmək tövsiyə edilmir. Mal Alışı/Satışı istifadə edin.</Form.Text>}
                                </Form.Group>
                            </>
                        )}
                    </Form>
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowModal(false)}>Ləğv et</Button>
                    <Button variant="primary" onClick={handleSave}>Yadda Saxla</Button>
                </Modal.Footer>
            </Modal>

            <Modal show={showHistoryModal} onHide={() => setShowHistoryModal(false)} size="xl" centered>
                <Modal.Header closeButton>
                    <Modal.Title><FaHistory className="me-2 text-muted"/>Tarixçə: <strong>{selectedProduct?.name}</strong></Modal.Title>
                </Modal.Header>
                <Modal.Body style={{ maxHeight: '60vh', overflowY: 'auto' }}>
                    {historyLoading ? (
                        <div className="text-center py-4"><Spinner animation="border" variant="primary"/></div>
                    ) : historyData.length === 0 ? (
                        <div className="text-center py-4 text-muted">Hələ heç bir əməliyyat olmayıb.</div>
                    ) : (
                        <Table bordered hover size="sm" className="align-middle">
                            <thead className="bg-light sticky-top" style={{top: 0, zIndex: 1}}>
                                <tr>
                                    <th>Tarix</th>
                                    <th>Əməliyyat</th>
                                    <th>Tərəf (Kimdən/Kimə)</th>
                                    <th>İcraçı</th>
                                    <th className="text-center">Say</th>
                                    {canManage && <th>Qiymət</th>}
                                </tr>
                            </thead>
                            <tbody>
                                {historyData.map((h, i) => (
                                    <tr key={i} className={h.type === 'PURCHASE' || h.type === 'RETURN' ? "table-success" : ""}>
                                        <td className="small text-muted" style={{width: '160px'}}>{renderDate(h.date)}</td>
                                        <td>
                                            {h.type === 'PURCHASE' && <Badge bg="success"><FaArrowDown className="me-1"/> Alış</Badge>}
                                            {h.type === 'SALE' && <Badge bg="warning" text="dark"><FaArrowUp className="me-1"/> Satış</Badge>}
                                            {h.type === 'RETURN' && <Badge bg="info" text="dark"><FaArrowDown className="me-1"/> Vozvrat</Badge>}
                                        </td>
                                        <td className="small fw-bold">{h.relatedParty || "-"}</td>
                                        <td className="small text-muted">
                                            <FaUser className="me-1 text-secondary"/>
                                            {h.operator || "Sistem"}
                                        </td>
                                        <td className="fw-bold text-center" style={{fontSize: '1.1em'}}>
                                            {h.type === 'SALE' ? "-" : "+"}{h.quantity}
                                        </td>
                                        {canManage && <td>{formatCurrency(h.price)}</td>}
                                    </tr>
                                ))}
                            </tbody>
                        </Table>
                    )}
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setShowHistoryModal(false)}>Bağla</Button>
                </Modal.Footer>
            </Modal>
        </Container>
    );
};

export default ProductList;
