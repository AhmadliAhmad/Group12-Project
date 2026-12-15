/**
 * Qiyməti Azərbaycan Valyutası formatına salır.
 * Nümunə: 1500 -> "1,500.00 ₼"
 * @param {number} value - Qiymət
 * @returns {string} - Formatlanmış mətn
 */
export const formatCurrency = (value) => {
    if (!value) return "0.00 ₼";
    return new Intl.NumberFormat('az-AZ', {
        style: 'currency',
        currency: 'AZN',
        minimumFractionDigits: 2
    }).format(value);
};