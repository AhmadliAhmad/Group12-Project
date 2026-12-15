import React, { useEffect, useState } from "react";
import {
  Container,
  Table,
  Button,
  Modal,
  Badge,
  Form,
  Row,
  Col,
  InputGroup,
  Spinner,
} from "react-bootstrap";
import {
  FaHistory,
  FaSearch,
  FaEye,
  FaCalendarAlt,
  FaBuilding,
  FaFileInvoiceDollar,
  FaBoxOpen,
  FaStoreAlt,
  FaStore,
} from "react-icons/fa";
import { getAllPurchases } from "../api/purchaseService";
import { formatCurrency } from "../utils/currency";
import { getCurrentUser } from "../api/authService";
import { getAllStores } from "../api/storeService";

const PurchaseHistoryPage = () => {
  const user = getCurrentUser();
  const isSuperAdmin = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN'); 
  const hasMultipleStores = user?.managedStoreIds && user.managedStoreIds.length > 1;
  const showStoreDropdown = isSuperAdmin || hasMultipleStores;

  const [purchases, setPurchases] = useState([]);
  const [stores, setStores] = useState([]);
  const [loading, setLoading] = useState(true);
  const [searchTerm, setSearchTerm] = useState("");
  
  const defaultStore = isSuperAdmin ? 'all' : (hasMultipleStores ? String(user.managedStoreIds[0]) : String(user.storeId));
  const [selectedStore, setSelectedStore] = useState(defaultStore);

  const [showModal, setShowModal] = useState(false);
  const [selectedPurchase, setSelectedPurchase] = useState(null);

  useEffect(() => {
    loadData();
  }, [selectedStore]);

  const loadData = async () => {
    setLoading(true);
    try {
      const targetStoreId = selectedStore !== 'all' ? selectedStore : (isSuperAdmin ? null : user.storeId);
      const response = await getAllPurchases(targetStoreId);

      let dataArray = [];
      if (Array.isArray(response)) {
        dataArray = response;
      } else if (response && Array.isArray(response.data)) {
        dataArray = response.data;
      } else if (response && typeof response === "object") {
        dataArray = [response];
      }

      const sortedData = dataArray.sort((a, b) => {
        const dateA = new Date(a.purchaseDate || a.createdAt);
        const dateB = new Date(b.purchaseDate || b.createdAt);
        return dateB - dateA;
      });

      setPurchases(sortedData);

      if (showStoreDropdown) {
          const storesData = await getAllStores();
          let allStores = Array.isArray(storesData) ? storesData : (storesData?.data || []);
          if (!isSuperAdmin && hasMultipleStores) {
              allStores = allStores.filter(s => user.managedStoreIds.includes(s.id));
          }
          setStores(allStores);
      }
    } catch (error) {
      console.error("Alış tarixçəsi yüklənmədi:", error);
    } finally {
      setLoading(false);
    }
  };

  const handleShowDetails = (purchase) => {
    setSelectedPurchase(purchase);
    setShowModal(true);
  };

  // --- AXTARIŞ (DTO SAHƏLƏRİNƏ GÖRƏ: supplierName, invoiceNumber) ---
  const filteredPurchases = purchases.filter(
    (p) =>
      (p.supplierName?.toLowerCase() || "").includes(
        searchTerm.toLowerCase(),
      ) ||
      (p.invoiceNumber?.toLowerCase() || "").includes(searchTerm.toLowerCase()),
  );

  const renderDate = (dateString) => {
    if (!dateString) return "-";
    const date = new Date(dateString);
    return `${date.toLocaleDateString("az-AZ")} ${date.toLocaleTimeString("az-AZ", { hour: "2-digit", minute: "2-digit" })}`;
  };

  return (
    <Container className="mt-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h2 className="text-primary">
          <FaHistory className="me-2" /> Alış Tarixçəsi
        </h2>
        <Badge bg="secondary">Cəmi: {filteredPurchases.length}</Badge>
      </div>

      <Row className="mb-3">
        {showStoreDropdown && (
            <Col md={3}>
                <InputGroup>
                    <InputGroup.Text className="bg-white border-end-0 text-primary"><FaStoreAlt/></InputGroup.Text>
                    <Form.Select 
                        value={selectedStore}
                        onChange={(e) => setSelectedStore(e.target.value)}
                        className="border-start-0 ps-2 fw-bold text-primary"
                        style={{ cursor: 'pointer' }}
                    >
                        {isSuperAdmin && <option value="all">Bütün Filiallar (Hamısı)</option>}
                        {stores.map(store => (
                            <option key={store.id} value={store.id}>{store.name}</option>
                        ))}
                    </Form.Select>
                </InputGroup>
            </Col>
        )}
        <Col md={showStoreDropdown ? 9 : 12}>
          <InputGroup>
            <InputGroup.Text className="bg-white">
              <FaSearch className="text-muted" />
            </InputGroup.Text>
            <Form.Control
              placeholder="Şirkət adı və ya Qaimə nömrəsi axtar..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
            />
          </InputGroup>
        </Col>
      </Row>

      {loading ? (
        <div className="text-center py-5">
          <Spinner animation="border" variant="primary" />
        </div>
      ) : (
        <div className="table-responsive bg-white shadow-sm rounded">
          <Table hover className="align-middle mb-0">
            <thead className="bg-light text-secondary">
              <tr>
                <th>#ID</th>
                <th>
                  <FaFileInvoiceDollar className="me-1" /> Qaimə No
                </th>
                <th>
                  <FaBuilding className="me-1" /> Şirkət
                </th>
                <th>
                  <FaCalendarAlt className="me-1" /> Tarix
                </th>
                <th>İcraçı</th>
                <th>Məbləğ</th>
                <th className="text-center">Əməliyyat</th>
              </tr>
            </thead>
            <tbody>
              {filteredPurchases.length > 0 ? (
                filteredPurchases.map((p) => (
                  <tr key={p.id}>
                    <td>{p.id}</td>
                    {/* ✅ DTO DƏYİŞİKLİYİ: invoiceNumber */}
                    <td className="fw-bold text-primary">
                      {p.invoiceNumber || "Avto"}
                    </td>

                    {/* ✅ DTO DƏYİŞİKLİYİ: supplierName */}
                    <td className="fw-bold">
                      {p.supplierName || <Badge bg="secondary">Naməlum</Badge>}
                    </td>

                    <td>{renderDate(p.purchaseDate)}</td>

                    {/* ✅ DTO DƏYİŞİKLİYİ: userName */}
                    <td className="small text-muted">
                      {p.userName || "Sistem"}
                    </td>

                    <td className="fw-bold text-success">
                      {formatCurrency(p.totalAmount)}
                    </td>
                    <td className="text-center">
                      <Button
                        variant="outline-info"
                        size="sm"
                        onClick={() => handleShowDetails(p)}
                      >
                        <FaEye className="me-1" /> Məhsullar
                      </Button>
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan="7" className="text-center py-4 text-muted">
                    Məlumat tapılmadı.
                  </td>
                </tr>
              )}
            </tbody>
          </Table>
        </div>
      )}

      {/* --- DETALLAR MODALI --- */}
      <Modal
        show={showModal}
        onHide={() => setShowModal(false)}
        size="lg"
        centered
      >
        <Modal.Header closeButton>
          <Modal.Title>
            <FaBuilding className="me-2 text-muted" />
            {selectedPurchase?.supplierName} -{" "}
            <span className="text-primary">
              {selectedPurchase?.invoiceNumber}
            </span>
          </Modal.Title>
        </Modal.Header>
        <Modal.Body>
          <div className="d-flex justify-content-between mb-3 p-2 bg-light rounded">
            <span>
              <strong>Tarix:</strong>{" "}
              {renderDate(selectedPurchase?.purchaseDate)}
            </span>
            <span>
              <strong>Ümumi Məbləğ:</strong>{" "}
              <span className="text-success fw-bold">
                {formatCurrency(selectedPurchase?.totalAmount)}
              </span>
            </span>
          </div>

          <h6 className="mb-3">
            <FaBoxOpen className="me-2" /> Alınan Məhsulların Siyahısı:
          </h6>

          <Table bordered size="sm">
            <thead className="table-light">
              <tr>
                <th>#</th>
                <th>Məhsul Adı</th>
                <th>Barkod</th>
                <th className="text-center">Sayı</th>
                <th className="text-end">Alış Qiyməti</th>
                <th className="text-end">Cəmi</th>
              </tr>
            </thead>
            <tbody>
              {selectedPurchase?.details?.map((item, index) => (
                <tr key={index}>
                  <td>{index + 1}</td>
                  {/* ✅ DTO DƏYİŞİKLİYİ: productName və barcode */}
                  <td className="fw-bold">{item.productName || "Silinib"}</td>
                  <td className="small text-muted">{item.barcode || "-"}</td>
                  <td className="text-center fw-bold">{item.quantity}</td>
                  <td className="text-end">
                    {formatCurrency(item.purchasePrice)}
                  </td>
                  {/* lineTotal Mapper-də hesablanıb */}
                  <td className="text-end fw-bold">
                    {formatCurrency(item.lineTotal)}
                  </td>
                </tr>
              ))}
            </tbody>
          </Table>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="secondary" onClick={() => setShowModal(false)}>
            Bağla
          </Button>
        </Modal.Footer>
      </Modal>
    </Container>
  );
};

export default PurchaseHistoryPage;
