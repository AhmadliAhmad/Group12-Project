import React, { useState, useEffect } from 'react';
import { Container, Tabs, Tab, Table, Button, Form, Card, Row, Col, Badge, Spinner } from 'react-bootstrap';
import { getAllStores } from '../api/storeService';
import { getAllProducts } from '../api/productService'; 
import { createTransfer, getIncomingTransfers, acceptTransfer, payStoreDebt, getDebtToStore } from '../api/transferService'; // ✅ Added getDebtToStore
import { formatCurrency } from '../utils/currency';
import { getCurrentUser } from '../api/authService'; // ✅ Added to get current User ID

const TransferPage = () => {
    const user = getCurrentUser(); // Current logged-in user (to know their Store ID)
    const [key, setKey] = useState('new');
    const [loading, setLoading] = useState(false);
    
    // Data States
    const [stores, setStores] = useState([]);
    const [products, setProducts] = useState([]);
    const [incomingTransfers, setIncomingTransfers] = useState([]);
    
    // ✅ NEW: State to store calculated debts for each store
    const [storeDebts, setStoreDebts] = useState({}); // Format: { storeId: amount }

    // New Transfer Form States
    const [selectedStore, setSelectedStore] = useState("");
    const [cart, setCart] = useState([]); 
    
    useEffect(() => {
        loadData();
    }, []);

    const loadData = async () => {
        setLoading(true);
        try {
            // 1. Load Stores
            const s = await getAllStores();
            let storeList = [];
            // Handle potential different response structures (array vs object with data)
            if (Array.isArray(s)) storeList = s;
            else if (s.data) storeList = s.data;
            setStores(storeList);

            // 2. Load Products
            const p = await getAllProducts(); 
            if (Array.isArray(p)) setProducts(p);
            else if (p.data) setProducts(p.data);

            // 3. Load Incoming Transfers
            const t = await getIncomingTransfers(); 
            // Safe check for array to prevent "map is not a function" error
            if (Array.isArray(t)) setIncomingTransfers(t);
            else if (t && t.data && Array.isArray(t.data)) setIncomingTransfers(t.data);
            else setIncomingTransfers([]);

            // ✅ 4. CALCULATE DEBTS (Loop through stores)
            if (user && user.storeId) {
                const debts = {};
                for (const store of storeList) {
                    // Calculate debt for other stores only (not our own)
                    if (String(store.id) !== String(user.storeId)) {
                        try {
                            const debtAmount = await getDebtToStore(store.id);
                            debts[store.id] = debtAmount;
                        } catch (err) {
                            console.error(`Could not calculate debt for Store ${store.id}`, err);
                            debts[store.id] = 0;
                        }
                    }
                }
                setStoreDebts(debts);
            }

        } catch (error) {
            console.error("Error loading data:", error);
            // Ensure state remains valid even on error
            if (!Array.isArray(incomingTransfers)) setIncomingTransfers([]); 
        } finally {
            setLoading(false);
        }
    };

    // --- TRANSFER LOGIC ---
    const addToCart = (product) => {
        const exist = cart.find(c => c.id === product.id);
        if(exist) return;
        setCart([...cart, {...product, quantity: 1}]);
    };

    const removeFromCart = (id) => {
        setCart(cart.filter(c => c.id !== id));
    };

    const handleSendTransfer = async () => {
        if(!selectedStore || cart.length === 0) {
            alert("Zəhmət olmasa Mağaza və Məhsul seçin!");
            return;
        }
        
        try {
            await createTransfer({
                toStoreId: selectedStore,
                items: cart.map(c => ({ productId: c.id, quantity: parseInt(c.quantity) }))
            });
            alert("Transfer uğurla göndərildi! ✅");
            setCart([]);
            loadData();
        } catch(e) {
            console.error(e);
            alert("Xəta baş verdi!");
        }
    };

    // --- ACCEPT TRANSFER ---
    const handleAccept = async (id) => {
        if(window.confirm("Malları stoka əlavə etmək istəyirsiniz?")) {
            try {
                await acceptTransfer(id);
                alert("Məhsullar qəbul edildi və stoka vuruldu! ✅");
                loadData(); // Reload to update stock and debts
            } catch (error) {
                alert("Qəbul edilmədi. Xəta!");
            }
        }
    };

    // --- PAY DEBT ---
    const handlePayDebt = async (storeId) => {
        const currentDebt = storeDebts[storeId] || 0;
        const amountStr = prompt(`Cari Borc: ${formatCurrency(currentDebt)}\nNə qədər ödəniş edirsiniz (AZN)?`);
        
        if(amountStr && parseFloat(amountStr) > 0) {
            try {
                await payStoreDebt(storeId, parseFloat(amountStr));
                alert("Ödəniş qeydə alındı! ✅");
                loadData(); // Reload to update debt balance
            } catch (error) {
                alert("Ödəniş xətası.");
            }
        }
    };

    return (
        <Container className="mt-4">
            <h2>📦 Filiallar Arası Transfer</h2>
            
            <Tabs activeKey={key} onSelect={(k) => setKey(k)} className="mb-3">
                
                {/* 1. SEND NEW TRANSFER */}
                <Tab eventKey="new" title="📤 Mal Göndər">
                    <Row>
                        <Col md={4}>
                            <Card className="p-3 shadow-sm mb-3">
                                <Form.Group className="mb-3">
                                    <Form.Label className="fw-bold">Hansı Filiala?</Form.Label>
                                    <Form.Select value={selectedStore} onChange={e=>setSelectedStore(e.target.value)}>
                                        <option value="">Seçin...</option>
                                        {/* Filter out current user's store */}
                                        {stores.filter(s => String(s.id) !== String(user?.storeId)).map(s => (
                                            <option key={s.id} value={s.id}>{s.name}</option>
                                        ))}
                                    </Form.Select>
                                </Form.Group>
                                <hr/>
                                <h6>Məhsul Seçimi:</h6>
                                <div style={{height: '400px', overflowY: 'auto', border: '1px solid #eee', borderRadius: '5px'}}>
                                    {products.map(p => (
                                        <div key={p.id} className="p-2 border-bottom d-flex justify-content-between align-items-center pointer hover-bg" 
                                             style={{cursor: 'pointer'}}
                                             onClick={() => addToCart(p)}>
                                            <span style={{fontSize: '0.9rem'}}>{p.name}</span>
                                            <Badge bg={p.stockQuantity > 0 ? "success" : "danger"}>{p.stockQuantity}</Badge>
                                        </div>
                                    ))}
                                </div>
                            </Card>
                        </Col>
                        <Col md={8}>
                            <Card className="p-3 shadow-sm">
                                <h4>Göndəriləcək Mallar</h4>
                                <Table striped bordered hover size="sm">
                                    <thead><tr><th>Ad</th><th style={{width: '100px'}}>Say</th><th>Sil</th></tr></thead>
                                    <tbody>
                                        {cart.length === 0 ? (
                                            <tr><td colSpan={3} className="text-center text-muted">Səbət boşdur</td></tr>
                                        ) : (
                                            cart.map((item, idx) => (
                                                <tr key={idx}>
                                                    <td>{item.name}</td>
                                                    <td>
                                                        <Form.Control type="number" size="sm" value={item.quantity} onChange={(e)=>{
                                                            const newCart = [...cart];
                                                            newCart[idx].quantity = e.target.value;
                                                            setCart(newCart);
                                                        }} />
                                                    </td>
                                                    <td>
                                                        <Button variant="danger" size="sm" onClick={() => removeFromCart(item.id)}>X</Button>
                                                    </td>
                                                </tr>
                                            ))
                                        )}
                                    </tbody>
                                </Table>
                                <Button size="lg" variant="primary" onClick={handleSendTransfer} disabled={cart.length === 0}>
                                    Təsdiqlə və Göndər
                                </Button>
                            </Card>
                        </Col>
                    </Row>
                </Tab>

                {/* 2. INCOMING TRANSFERS */}
                <Tab eventKey="incoming" title={`📥 Gələn Mallar (${incomingTransfers.length})`}>
                    {loading ? (
                        <div className="text-center"><Spinner animation="border"/></div>
                    ) : (
                        <Table hover striped bordered className="mt-3">
                            <thead className="bg-light">
                                <tr>
                                    <th>ID</th>
                                    <th>Kimdən (Filial)</th>
                                    <th>Tarix</th>
                                    <th>Məbləğ (Maya)</th>
                                    <th>Status</th>
                                    <th>Əməliyyat</th>
                                </tr>
                            </thead>
                            <tbody>
                                {/* Safe Check: Use Array.isArray */}
                                {Array.isArray(incomingTransfers) && incomingTransfers.length > 0 ? (
                                    incomingTransfers.map(t => (
                                        <tr key={t.id}>
                                            <td>#{t.id}</td>
                                            {/* Handle object nesting safely */}
                                            <td>{t.fromStore ? t.fromStore.name : "Naməlum"}</td>
                                            <td>{t.date ? new Date(t.date).toLocaleDateString() : "-"}</td>
                                            <td>{formatCurrency(t.totalAmount)}</td>
                                            <td><Badge bg="warning" text="dark">{t.status}</Badge></td>
                                            <td>
                                                <Button variant="success" size="sm" onClick={() => handleAccept(t.id)}>
                                                    Qəbul Et (Stoka Vur)
                                                </Button>
                                            </td>
                                        </tr>
                                    ))
                                ) : (
                                    <tr>
                                        <td colSpan={6} className="text-center py-4">Gözləyən transfer yoxdur.</td>
                                    </tr>
                                )}
                            </tbody>
                        </Table>
                    )}
                </Tab>

                {/* 3. STORE DEBTS & PAYMENT */}
                <Tab eventKey="debt" title="💰 Filial Borcları">
                    <Card className="p-3 shadow-sm mt-3">
                        <Table striped bordered hover>
                            <thead className="bg-light">
                                <tr>
                                    <th>Filial</th>
                                    <th>Cari Borcunuz</th>
                                    <th>Əməliyyat</th>
                                </tr>
                            </thead>
                            <tbody>
                                {/* Display only other stores, not the user's own store */}
                                {stores.filter(s => String(s.id) !== String(user?.storeId)).map(s => (
                                    <tr key={s.id}>
                                        <td className="align-middle fw-bold">{s.name}</td>
                                        
                                        {/* ✅ Show Real Calculated Debt */}
                                        <td className={`align-middle fw-bold ${storeDebts[s.id] > 0 ? 'text-danger' : 'text-success'}`}>
                                            {formatCurrency(storeDebts[s.id] || 0)}
                                        </td>
                                        
                                        <td>
                                            <Button variant="outline-success" size="sm" onClick={() => handlePayDebt(s.id)}>
                                                Ödəniş Et
                                            </Button>
                                        </td>
                                    </tr>
                                ))}
                                {stores.length <= 1 && (
                                    <tr><td colSpan={3} className="text-center text-muted">Başqa filial yoxdur.</td></tr>
                                )}
                            </tbody>
                        </Table>
                    </Card>
                </Tab>

            </Tabs>
        </Container>
    );
};

export default TransferPage;