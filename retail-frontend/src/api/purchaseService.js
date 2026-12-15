import api from './axiosConfig';

// 1. Yeni Mal Alışı (Qaimə) yaratmaq
export const createPurchase = async (purchaseData) => {
    try {
        const response = await api.post('/purchases', purchaseData);
        return response.data;
    } catch (error) {
        console.error("Alış yaratarkən xəta:", error);
        throw error;
    }
};

// 2. Bütün alışları gətirmək (Hesabat və Tarixçə üçün)
export const getAllPurchases = async () => {
    try {
        const response = await api.get('/purchases');

        // Backend-dən gələn datanın formatını yoxlayırıq
        // (Birbaşa array gələ bilər və ya { data: [] } içində gələ bilər)
        if (Array.isArray(response.data)) {
            return response.data;
        } else if (response.data && Array.isArray(response.data.data)) {
            return response.data.data;
        }
        
        return [];
    } catch (error) {
        console.error("Alışları gətirərkən xəta:", error);
        return [];
    }
};