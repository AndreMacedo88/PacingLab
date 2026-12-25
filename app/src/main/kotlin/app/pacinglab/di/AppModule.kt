package app.pacinglab.di

import android.content.Context
import app.pacinglab.core.data.reminder.IllnessNotifier
import app.pacinglab.core.data.reminder.QuestionNotifier
import app.pacinglab.core.data.repository.HomeScreenWidget
import app.pacinglab.core.data.sync.AfterSync
import app.pacinglab.core.maps.MapLibreSnapshots
import app.pacinglab.core.maps.MapSnapshots
import app.pacinglab.notification.PlatformIllnessNotifier
import app.pacinglab.notification.PlatformQuestionNotifier
import app.pacinglab.widget.WidgetRefresher
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Injected wherever "now" matters, so tests can fix the time. */
    @Provides
    fun clock(): Clock = PhoneClock

    /** One renderer for the whole app, so that its image cache survives navigation. */
    @Provides
    @Singleton
    fun mapSnapshots(@ApplicationContext context: Context): MapSnapshots = MapLibreSnapshots(context)
}

@Module
@InstallIn(SingletonComponent::class)
interface AppBindings {
    /** The home-screen widget is redrawn after every sync. */
    @Binds
    @IntoSet
    fun widget(refresher: WidgetRefresher): AfterSync

    /** Settings redraw it when its measures change. */
    @Binds
    fun homeScreenWidget(refresher: WidgetRefresher): HomeScreenWidget

    /** The morning and gym questions, answered on the notification itself. */
    @Binds
    fun questionNotifier(notifier: PlatformQuestionNotifier): QuestionNotifier

    @Binds
    fun illnessNotifier(notifier: PlatformIllnessNotifier): IllnessNotifier
}
