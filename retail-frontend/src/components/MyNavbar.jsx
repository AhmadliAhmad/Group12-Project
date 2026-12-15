import React, { useState } from "react";
import { Navbar, Nav, Container, Button } from "react-bootstrap";
import { Link } from "react-router-dom";
import {
  FaUndo,
  FaSignOutAlt,
  FaUserCog,
  FaStore,
  FaExchangeAlt,
  FaChartLine,
  FaBoxOpen,
  FaWallet,
  FaTruck,
  FaHistory,
  FaShoppingCart,
  FaRobot,
} from "react-icons/fa";
import { logoutUser, getCurrentUser } from "../api/authService";

const MyNavbar = () => {
  const user = getCurrentUser();
  const [expanded, setExpanded] = useState(false);

  // --- SƏLAHİYYƏT YOXLAMASI ---

  // 1. YALNIZ SATICI (Yeni Satış etmək üçün)
  const isSeller =
    user && (user.role === "SELLER" || user.role === "ROLE_SELLER");

  // 2. ADMIN, MÜDÜR və ya MENECER (Kassa üçün)
  const isManagerOrAdmin =
    user &&
    (user.role === "ADMIN" ||
      user.role === "MUDUR" ||
      user.role === "MANAGER" ||
      user.role === "ROLE_ADMIN" ||
      user.role === "ROLE_MANAGER" ||
      user.role === "ROLE_MUDUR");

  // 3. ADMIN və ya MENECER (Hesabatlar, İşçilər, və s. idarəetmə üçün)
  const canManage =
    user &&
    (user.role === "ADMIN" ||
      user.role === "MANAGER" ||
      user.role === "ROLE_ADMIN" ||
      user.role === "ROLE_MANAGER");

  // 3. YALNIZ ADMIN (Filiallar və İşçilər üçün)
  const isAdmin = user && (user.role === "ADMIN" || user.role === "ROLE_ADMIN");

  const closeMenu = () => setExpanded(false);

  return (
    <>
      <Navbar
        expanded={expanded}
        onToggle={() => setExpanded(!expanded)}
        bg="dark"
        variant="dark"
        expand="lg"
        className="mb-4 shadow-sm"
      >
        <Container>
          <Navbar.Brand as={Link} to="/" onClick={closeMenu}>
            🛠️ Sanitar Texnika POS
          </Navbar.Brand>
          <Navbar.Toggle aria-controls="basic-navbar-nav" />
          <Navbar.Collapse id="basic-navbar-nav">
            <Nav className="me-auto">
              {/* HAMI GÖRƏ BİLƏR */}
              <Nav.Link as={Link} to="/products" onClick={closeMenu}>
                <FaBoxOpen className="me-1" /> Anbar
              </Nav.Link>

              {/* ✅ YALNIZ SATICI (SELLER) GÖRƏ BİLƏR */}
              {isSeller && (
                <Nav.Link
                  as={Link}
                  to="/pos"
                  onClick={closeMenu}
                  className="text-success fw-bold"
                >
                  <FaShoppingCart className="me-1" /> Satış
                </Nav.Link>
              )}

              {/* HAMI GÖRƏ BİLƏR */}
              <Nav.Link as={Link} to="/sales-history" onClick={closeMenu}>
                <FaHistory className="me-1" /> Satış Tarixçəsi
              </Nav.Link>
              <Nav.Link as={Link} to="/customers" onClick={closeMenu}>
                👥 Müştərilər
              </Nav.Link>
              <Nav.Link as={Link} to="/companies" onClick={closeMenu}>
                🏭 Şirkətlər
              </Nav.Link>

              {/* ✅ MAL ALIŞI və ALIŞ TARİXÇƏSİ - İNDİ HAMI GÖRƏ BİLƏR (Satıcı, Müdür, Admin) */}
              <Nav.Link as={Link} to="/purchase" onClick={closeMenu}>
                <FaTruck className="me-1" /> Mal Alışı
              </Nav.Link>
              <Nav.Link as={Link} to="/purchase-history" onClick={closeMenu}>
                <FaHistory className="me-1" /> Alış Tarixçəsi
              </Nav.Link>

              <Nav.Link as={Link} to="/transfers" onClick={closeMenu}>
                <FaExchangeAlt className="me-1" /> Transfer
              </Nav.Link>

              {/* ✅ KASSA - YALNIZ ADMIN VƏ MUDUR GÖRƏ BİLƏR */}
              {isManagerOrAdmin && (
                <Nav.Link as={Link} to="/finance" onClick={closeMenu}>
                  <FaWallet className="me-1" /> Kassa
                </Nav.Link>
              )}

              {/* AI sifariş tövsiyəsi - ADMIN, MENECER və MÜDÜR */}
              {isManagerOrAdmin && (
                <Nav.Link as={Link} to="/ai-reorder" onClick={closeMenu} className="text-info fw-bold">
                  <FaRobot className="me-1" /> AI Sifariş
                </Nav.Link>
              )}

              <Nav.Link
                as={Link}
                to="/return"
                onClick={closeMenu}
                className="text-danger fw-bold ms-lg-2"
              >
                <FaUndo className="me-1" /> Qaytarma
              </Nav.Link>

              {/* ✅ MENECER VƏ ADMIN GÖRƏ BİLƏR (Menecer öz filialını idarə edir) */}
              {canManage && (
                <>
                  <Nav.Link
                    as={Link}
                    to="/reports"
                    onClick={closeMenu}
                    className="text-warning fw-bold ms-lg-2"
                  >
                    <FaChartLine className="me-1" /> Hesabatlar
                  </Nav.Link>
                  
                  <Nav.Link
                    as={Link}
                    to="/admin-safe"
                    onClick={closeMenu}
                    className="text-warning fw-bold ms-lg-2"
                  >
                    <FaWallet className="me-1" /> Admin Kassası
                  </Nav.Link>
                  <Nav.Link
                    as={Link}
                    to="/users"
                    onClick={closeMenu}
                    className="text-warning fw-bold ms-lg-2"
                  >
                    <FaUserCog className="me-1" /> İşçilər
                  </Nav.Link>
                </>
              )}

              {/* ✅ YALNIZ ADMIN GÖRƏ BİLƏR (Qlobal) */}
              {isAdmin && (
                <>
                  <Nav.Link
                    as={Link}
                    to="/stores"
                    onClick={closeMenu}
                    className="text-warning fw-bold ms-lg-2"
                  >
                    <FaStore className="me-1" /> Filiallar
                  </Nav.Link>
                </>
              )}
            </Nav>

            <Nav>
              {user && (
                <div className="d-flex align-items-center gap-3 mt-3 mt-lg-0">
                  <Navbar.Text className="text-white">
                    Xoş gəldin,{" "}
                    <strong>{user.fullName || user.username}</strong>
                    <span className="badge bg-secondary ms-2">{user.role}</span>
                  </Navbar.Text>

                  <Button
                    variant="outline-light"
                    size="sm"
                    onClick={() => {
                      closeMenu();
                      logoutUser();
                    }}
                  >
                    <FaSignOutAlt className="me-1" /> Çıxış
                  </Button>
                </div>
              )}
            </Nav>
          </Navbar.Collapse>
        </Container>
      </Navbar>
    </>
  );
};

export default MyNavbar;