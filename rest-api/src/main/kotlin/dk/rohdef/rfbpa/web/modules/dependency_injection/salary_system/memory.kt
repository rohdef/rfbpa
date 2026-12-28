package dk.rohdef.rfbpa.web.modules.dependency_injection.salary_system

import dk.rohdef.helperplanning.MemorySalarySystemRepository
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.rfbpa.web.LoggingSalarySystemRepository
import org.koin.core.module.Module

fun Module.memory() {
    single<SalarySystemRepository<*, *>> { LoggingSalarySystemRepository(MemorySalarySystemRepository()) }
}