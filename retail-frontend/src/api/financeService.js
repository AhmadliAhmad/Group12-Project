import axios from './axiosConfig'; // Config faylını çağırırıq

// Backend Controller-dəki əsas yol (Məs: @RequestMapping("/api/finance"))
const API_URL = "/finance";

// 1. Bütün əməliyyatları gətir (Filial filteri dəstəyi ilə)
export const getAllTransactions = async (storeId = null) => {
    // Əgər storeId varsa, parametr kimi göndəririk (?storeId=1)
    const params = storeId ? { storeId } : {};
    
    // Backenddə @GetMapping("/finance") və ya @GetMapping("/finance/transactions") ola bilər
    // Sizin kodda '/finance' idi, onu saxladım:
    const response = await axios.get(API_URL, { params });
    return response.data;
};

// 2. Yeni əməliyyat yarat (Mədaxil / Məxaric)
export const createTransaction = async (data) => {
    // Sizin kodda: @PostMapping("/finance/transaction")
    const response = await axios.post(`${API_URL}/transaction`, data);
    return response.data;
};

// 3. Əməliyyatı sil (BU ÇATIŞMIRDI - Admin üçün lazımdır)
export const deleteTransaction = async (id) => {
    // Backenddə: @DeleteMapping("/finance/{id}")
    const response = await axios.delete(`${API_URL}/${id}`);
    return response.data;
};

// 3.1. Əməliyyatı yenilə
export const updateTransaction = async (id, data) => {
    const response = await axios.put(`${API_URL}/${id}`, data);
    return response.data;
};

// 4. Kassa balansını gətir (Backend hesablayırsa)
export const getCashBalance = async (storeId = null) => {
    try {
        const params = storeId ? { storeId } : {};
        const response = await axios.get(`${API_URL}/balance`, { params }); 
        return response.data;
    } catch (error) {
        console.error("Balans gətirilərkən xəta:", error);
        return 0; 
    }
};

// 5. Müdürün kassasının balansını gətir
export const getManagerBalance = async (storeId = null) => {
    try {
        const params = storeId ? { storeId } : {};
        const response = await axios.get(`${API_URL}/manager-balance`, { params }); 
        return response.data;
    } catch (error) {
        console.error("Müdürün balansı gətirilərkən xəta:", error);
        return 0; 
    }
};

// 5.1 Admin kassasının tarixçəsi (storeId boşdursa Admin bütün filialları görür)
export const getManagerSafeHistory = async (storeId = null) => {
    const params = storeId ? { storeId } : {};
    const response = await axios.get(`${API_URL}/manager-safe`, { params });
    return response.data;
};

// 6. Müdürün kassasına köçür
export const transferToManagerSafe = async (amount, storeId = null) => {
    // amount query string kimi göndərilməlidir
    const params = new URLSearchParams();
    params.append('amount', amount);
    if (storeId) {
        params.append('storeId', storeId);
    }
    const response = await axios.post(`${API_URL}/transfer-to-manager?${params.toString()}`);
    return response.data;
};