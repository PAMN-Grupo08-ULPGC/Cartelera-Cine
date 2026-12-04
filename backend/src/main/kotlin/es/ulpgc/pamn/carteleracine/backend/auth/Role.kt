package es.ulpgc.pamn.carteleracine.backend.auth

/** Rol de una cuenta. En la base de datos se guarda por su nombre (CHECK de V1). */
enum class Role { CUSTOMER, WORKER, ADMIN }
