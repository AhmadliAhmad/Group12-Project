import api from './axiosConfig'; // <--- BU SƏTİR MÜTLƏQ OLMALIDIR

// Bütün şirkətləri gətir
export const getAllCompanies = async () => {
    const response = await api.get('/companies');
    return response.data;
};

// Yeni şirkət yarat
export const createCompany = async (companyData) => {
    return await api.post('/companies', companyData);
};

// Şirkət məlumatlarını yenilə
export const updateCompany = async (id, companyData) => {
    return await api.put(`/companies/${id}`, companyData);
};

// Şirkəti sil
export const deleteCompany = async (id) => {
    return await api.delete(`/companies/${id}`);
};

// Şirkətə Ödəniş et (Borcu azalt)
export const payToCompany = async (id, amount) => {
    // Backend-də bu endpoint olmalıdır (CompanyController)
    return await api.post(`/companies/${id}/pay?amount=${amount}`);
};

// Şirkətə Adminin Kassasından Ödəniş et (Yalnız Admin)
export const payFromManagerSafe = async (id, amount, storeId) => {
    let url = `/companies/${id}/pay-from-manager?amount=${amount}`;
    if (storeId) {
        url += `&storeId=${storeId}`;
    }
    return await api.post(url);
};

// Borcu artır (Bu artıq PurchaseService tərəfindən edilir, amma burada saxlaya bilərsiniz)
export const increaseDebt = async (id, amount) => {
    return await api.post(`/companies/${id}/debt?amount=${amount}`);
};

// --- YENİ ƏLAVƏ: Şirkətə edilən ödənişləri gətir (Tarixçə üçün) ---
export const getCompanyPayments = async (id) => {
    const response = await api.get(`/companies/${id}/payments`);
    return response.data;
};