package com.billform.cdmanager.domain.policy

import com.billform.cdmanager.domain.model.Certificate

/**
 * 存单排序：按到期日期升序，同日按创建时间升序（保证稳定）。
 * 见 docs/03-规格契约.md UC-09 / UC-05。
 */
val CertificateMaturityComparator: Comparator<Certificate> =
    compareBy<Certificate> { it.maturityDate }.thenBy { it.createdAt }
