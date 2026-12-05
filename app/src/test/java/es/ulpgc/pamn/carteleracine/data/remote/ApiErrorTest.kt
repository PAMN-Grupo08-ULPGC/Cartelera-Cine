package es.ulpgc.pamn.carteleracine.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ApiErrorTest {
    private fun httpError(status: Int, body: String) =
        HttpException(Response.error<Unit>(status, body.toResponseBody("application/problem+json".toMediaType())))

    @Test fun `sin conexion es Network`() = assertEquals(ApiError.Network, IOException("timeout").toApiError())

    @Test fun `401 invalid-credentials es Problem con su type`() {
        val error = httpError(401, """{"type":"/problems/invalid-credentials","title":"x","status":401}""").toApiError()
        assertEquals(ApiError.Problem(ProblemTypes.INVALID_CREDENTIALS), error)
    }

    @Test fun `409 lleva el error del campo email`() {
        val body = """{"type":"/problems/email-already-registered","title":"x","status":409,
            "errors":[{"field":"email","message":"Email is already registered"}]}"""
        val error = httpError(409, body).toApiError() as ApiError.Problem
        assertEquals("email", error.fieldErrors.single().field)
    }

    @Test fun `500 sin cuerpo es Unexpected`() = assertEquals(ApiError.Unexpected, httpError(500, "").toApiError())
}
