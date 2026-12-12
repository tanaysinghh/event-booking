/**
 * Money is handled in integer paise (D-20). The API sends prices as JSON numbers with at most two decimals;
 * rounding x100 once makes them exact integers, so totals never pick up binary floating-point drift.
 */
export const toPaise = (rupees: number): number => Math.round(rupees * 100)

export const totalPaise = (unitPrice: number, tickets: number): number => toPaise(unitPrice) * tickets

const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2 })

export const formatInr = (paise: number): string => inr.format(paise / 100)
